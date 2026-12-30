package com.kelasnotif.app.ui

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.kelasnotif.app.R
import com.kelasnotif.app.api.ApiClient
import com.kelasnotif.app.api.Category
import com.kelasnotif.app.api.Course
import com.kelasnotif.app.api.TaskItem
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

class TaskListFragment : Fragment() {
    private lateinit var btnRangeEnd: Button
    private lateinit var btnRangeStart: Button
    private lateinit var chipHariIni: Chip
    private lateinit var chipMingguIni: Chip
    private lateinit var chipSemua: Chip
    private var customEnd: LocalDate? = null
    private var customStart: LocalDate? = null
    private lateinit var etSearch: TextInputEditText
    private lateinit var layoutFilterLanjutan: LinearLayout
    private lateinit var layoutSearch: TextInputLayout
    private lateinit var pbTasks: ProgressBar
    private lateinit var progressTugas: LinearProgressIndicator
    private lateinit var spinnerCategory: Spinner
    private lateinit var spinnerCourse: Spinner
    private lateinit var spinnerStatus: Spinner
    private lateinit var tvEmpty: TextView
    private lateinit var tvHeaderDone: TextView
    private lateinit var tvHeaderPending: TextView
    private lateinit var tvProgressKet: TextView
    private lateinit var tvProgressPercent: TextView

    private var courses: List<Course> = emptyList()
    private var categories: List<Category> = emptyList()
    private var baseTasks: List<TaskItem> = emptyList()
    private var deadlinesByTaskId: Map<Int, LocalDateTime> = emptyMap()
    private var chipMode: ChipMode = ChipMode.SEMUA
    private var searchQuery: String = ""

    private val pendingAdapter = TaskAdapter(
        showActions = true,
        onStatusClicked = { cycleStatus(it) },
        onEditClicked = { openForm(it) },
        onDeleteClicked = { confirmDelete(it) }
    )
    private val doneAdapter = TaskAdapter(
        showActions = true,
        onStatusClicked = { cycleStatus(it) },
        onEditClicked = { openForm(it) },
        onDeleteClicked = { confirmDelete(it) }
    )

    private enum class ChipMode { SEMUA, HARI_INI, MINGGU_INI }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_tasks, container, false)
        pbTasks = view.findViewById(R.id.pb_tasks)
        tvEmpty = view.findViewById(R.id.tv_task_empty)
        tvHeaderPending = view.findViewById(R.id.tv_header_pending)
        tvHeaderDone = view.findViewById(R.id.tv_header_done)
        spinnerCourse = view.findViewById(R.id.spinner_filter_course)
        spinnerCategory = view.findViewById(R.id.spinner_filter_category)
        spinnerStatus = view.findViewById(R.id.spinner_filter_status)
        layoutSearch = view.findViewById(R.id.layout_search)
        etSearch = view.findViewById(R.id.et_search)
        layoutFilterLanjutan = view.findViewById(R.id.layout_filter_lanjutan)
        chipSemua = view.findViewById(R.id.chip_semua)
        chipHariIni = view.findViewById(R.id.chip_hari_ini)
        chipMingguIni = view.findViewById(R.id.chip_minggu_ini)
        btnRangeStart = view.findViewById(R.id.btn_range_start)
        btnRangeEnd = view.findViewById(R.id.btn_range_end)
        tvProgressPercent = view.findViewById(R.id.tv_progress_percent)
        tvProgressKet = view.findViewById(R.id.tv_progress_ket)
        progressTugas = view.findViewById(R.id.progress_tugas)
        val rvPending = view.findViewById<RecyclerView>(R.id.rv_tasks_pending)
        rvPending.layoutManager = LinearLayoutManager(requireContext())
        rvPending.adapter = pendingAdapter
        val rvDone = view.findViewById<RecyclerView>(R.id.rv_tasks_done)
        rvDone.layoutManager = LinearLayoutManager(requireContext())
        rvDone.adapter = doneAdapter
        spinnerStatus.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, listOf("Semua status", "belum", "proses", "selesai"))
        view.findViewById<ImageButton>(R.id.btn_search).setOnClickListener {
            val show = layoutSearch.visibility != View.VISIBLE
            layoutSearch.visibility = if (show) View.VISIBLE else View.GONE
            if (show) {
                etSearch.requestFocus()
            } else if (etSearch.text.toString().isNotEmpty()) {
                etSearch.text?.clear()
            }
        }
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                searchQuery = s?.toString()?.trim() ?: ""
                applyLocalFilters()
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
        view.findViewById<ImageButton>(R.id.btn_filter_toggle).setOnClickListener {
            layoutFilterLanjutan.visibility = if (layoutFilterLanjutan.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        view.findViewById<ChipGroup>(R.id.chip_group).setOnCheckedStateChangeListener { _, checkedIds ->
            chipMode = when (checkedIds.firstOrNull()) {
                R.id.chip_hari_ini -> ChipMode.HARI_INI
                R.id.chip_minggu_ini -> ChipMode.MINGGU_INI
                else -> ChipMode.SEMUA
            }
            applyLocalFilters()
        }
        btnRangeStart.setOnClickListener { pickRangeDate(true) }
        btnRangeEnd.setOnClickListener { pickRangeDate(false) }
        updateRangeButtons()
        view.findViewById<Button>(R.id.btn_apply_filter).setOnClickListener {
            layoutFilterLanjutan.visibility = View.GONE
            applyLocalFilters()
        }
        view.findViewById<Button>(R.id.btn_reset_filter).setOnClickListener { resetFilters() }
        view.findViewById<Button>(R.id.btn_categories).setOnClickListener {
            CategoryDialog.show(requireContext()) {
                loadFilters()
            }
        }
        view.findViewById<FloatingActionButton>(R.id.fab_add_task).setOnClickListener { openForm(null) }
        return view
    }

    override fun onResume() {
        super.onResume()
        loadFilters()
    }

    private fun loadFilters() {
        val previousCourseId = selectedCourseId()
        val previousCategoryId = selectedCategoryId()
        ApiClient.getCourses { courseResult ->
            if (!isAdded) return@getCourses
            courseResult.fold(
                onSuccess = { list ->
                    courses = list
                    spinnerCourse.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, listOf("Semua matkul") + list.map { it.namaMatkul })
                    val index = list.indexOfFirst { previousCourseId != null && it.id == previousCourseId }
                    if (index >= 0) {
                        spinnerCourse.setSelection(index + 1)
                    }
                    applyLocalFilters()
                },
                onFailure = { error ->
                    Toast.makeText(context, "Gagal memuat daftar mata kuliah: ${error.message}", Toast.LENGTH_LONG).show()
                }
            )
        }
        ApiClient.getCategories { categoryResult ->
            if (!isAdded) return@getCategories
            categoryResult.fold(
                onSuccess = { list ->
                    categories = list
                    spinnerCategory.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, listOf("Semua kategori") + list.map { it.nama })
                    val index = list.indexOfFirst { previousCategoryId != null && it.id == previousCategoryId }
                    if (index >= 0) {
                        spinnerCategory.setSelection(index + 1)
                    }
                    applyLocalFilters()
                },
                onFailure = { error ->
                    Toast.makeText(context, "Gagal memuat daftar kategori: ${error.message}", Toast.LENGTH_LONG).show()
                }
            )
        }
        fetchTasksFromServer()
    }

    private fun updateChipCounts(all: List<TaskItem>) {
        val today = LocalDate.now()
        val weekStart = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val weekEnd = weekStart.plusDays(6)
        chipSemua.text = "Semua • ${all.size}"
        chipHariIni.text = "Hari ini • ${all.count { deadlinesByTaskId[it.id]?.toLocalDate() == today }}"
        chipMingguIni.text = "Minggu ini • ${all.count { d -> deadlinesByTaskId[d.id]?.toLocalDate()?.let { !it.isBefore(weekStart) && !it.isAfter(weekEnd) } == true }}"
    }

    private fun selectedCourseId(): Int? {
        val position = if (::spinnerCourse.isInitialized) spinnerCourse.selectedItemPosition else 0
        return if (position > 0) courses.getOrNull(position - 1)?.id else null
    }

    private fun selectedCategoryId(): Int? {
        val position = if (::spinnerCategory.isInitialized) spinnerCategory.selectedItemPosition else 0
        return if (position > 0) categories.getOrNull(position - 1)?.id else null
    }

    private fun selectedStatus(): String? {
        if (!::spinnerStatus.isInitialized) return null
        val position = spinnerStatus.selectedItemPosition
        if (position <= 0) return null
        return spinnerStatus.adapter.getItem(position).toString()
    }

    private fun fetchTasksFromServer() {
        pbTasks.visibility = View.VISIBLE
        ApiClient.getTasks(null, null, null) { result ->
            if (!isAdded) return@getTasks
            pbTasks.visibility = View.GONE
            result.fold(
                onSuccess = { tasks ->
                    baseTasks = tasks
                    deadlinesByTaskId = tasks.mapNotNull { task -> parseDeadline(task.deadline)?.let { task.id to it } }.toMap()
                    updateChipCounts(tasks)
                    applyLocalFilters()
                },
                onFailure = { error ->
                    Toast.makeText(context, "Gagal memuat tugas: ${error.message}", Toast.LENGTH_LONG).show()
                }
            )
        }
    }

    private fun applyLocalFilters() {
        if (!::tvProgressPercent.isInitialized) return
        val today = LocalDate.now()
        val weekStart = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val weekEnd = weekStart.plusDays(6)
        val selectedCourse = selectedCourseId()
        val selectedCategory = selectedCategoryId()
        val selectedStatus = selectedStatus()
        val rangeStart = customStart
        val rangeEnd = customEnd
        val filtered = baseTasks.filter { task ->
            val date = deadlinesByTaskId[task.id]?.toLocalDate()
            val dateOk = if (rangeStart != null || rangeEnd != null) {
                date != null && (rangeStart == null || !date.isBefore(rangeStart)) && (rangeEnd == null || !date.isAfter(rangeEnd))
            } else {
                when (chipMode) {
                    ChipMode.HARI_INI -> date == today
                    ChipMode.MINGGU_INI -> date != null && !date.isBefore(weekStart) && !date.isAfter(weekEnd)
                    ChipMode.SEMUA -> true
                }
            }
            val searchOk = searchQuery.isEmpty() ||
                task.judul.contains(searchQuery, ignoreCase = true) ||
                (task.namaMatkul ?: "").contains(searchQuery, ignoreCase = true)
            val dropdownsOk = (selectedCourse == null || task.courseId == selectedCourse) &&
                (selectedCategory == null || task.categoryId == selectedCategory) &&
                (selectedStatus == null || task.status == selectedStatus)
            dateOk && searchOk && dropdownsOk
        }
        val pending = filtered.filter { it.status != "selesai" }
        val done = filtered.filter { it.status == "selesai" }
        pendingAdapter.submit(pending)
        doneAdapter.submit(done)
        tvHeaderPending.visibility = if (pending.isEmpty()) View.GONE else View.VISIBLE
        tvHeaderDone.visibility = if (done.isEmpty()) View.GONE else View.VISIBLE
        tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
        val percent = if (filtered.isEmpty()) 0 else (done.size * 100) / filtered.size
        tvProgressPercent.text = "$percent%"
        tvProgressKet.text = if (filtered.isEmpty()) "Belum ada tugas pada filter ini." else "${done.size} dari ${filtered.size} tugas sudah selesai."
        progressTugas.setProgressCompat(percent, true)
    }

    private fun pickRangeDate(isStart: Boolean) {
        val current = (if (isStart) customStart else customEnd) ?: LocalDate.now()
        DatePickerDialog(requireContext(), { _, year, month, day ->
            val picked = LocalDate.of(year, month + 1, day)
            if (isStart) customStart = picked else customEnd = picked
            updateRangeButtons()
            applyLocalFilters()
        }, current.year, current.monthValue - 1, current.dayOfMonth).show()
    }

    private fun updateRangeButtons() {
        btnRangeStart.text = "Dari: ${customStart?.format(DISPLAY_DATE_FORMATTER) ?: "-"}"
        btnRangeEnd.text = "Sampai: ${customEnd?.format(DISPLAY_DATE_FORMATTER) ?: "-"}"
    }

    private fun resetFilters() {
        spinnerCourse.setSelection(0)
        spinnerCategory.setSelection(0)
        spinnerStatus.setSelection(0)
        customStart = null
        customEnd = null
        updateRangeButtons()
        if (etSearch.text.toString().isNotEmpty()) {
            etSearch.text?.clear()
        }
        chipSemua.isChecked = true
        chipMode = ChipMode.SEMUA
        applyLocalFilters()
    }

    private fun parseDeadline(deadline: String): LocalDateTime? = try {
        LocalDateTime.parse(deadline, API_DATETIME_FORMATTER)
    } catch (e: DateTimeParseException) {
        null
    }

    private fun cycleStatus(task: TaskItem) {
        val next = when (task.status) {
            "belum" -> "proses"
            "proses" -> "selesai"
            else -> "belum"
        }
        ApiClient.updateTask(task.copy(status = next)) { result ->
            result.fold(
                onSuccess = { fetchTasksFromServer() },
                onFailure = { error ->
                    Toast.makeText(context, "Gagal mengubah status: ${error.message}", Toast.LENGTH_LONG).show()
                }
            )
        }
    }

    private fun confirmDelete(task: TaskItem) {
        AlertDialog.Builder(requireContext())
            .setTitle("Hapus tugas?")
            .setMessage("Tugas \"${task.judul}\" akan dihapus dari database.")
            .setPositiveButton("Hapus") { _, _ ->
                ApiClient.deleteTask(task.id) { result ->
                    result.fold(
                        onSuccess = { fetchTasksFromServer() },
                        onFailure = { error ->
                            Toast.makeText(context, "Gagal menghapus: ${error.message}", Toast.LENGTH_LONG).show()
                        }
                    )
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun openForm(task: TaskItem?) {
        val intent = Intent(requireContext(), TaskFormActivity::class.java)
        if (task != null) {
            intent.putExtra(TaskFormActivity.EXTRA_TASK_ID, task.id)
            intent.putExtra(TaskFormActivity.EXTRA_JUDUL, task.judul)
            intent.putExtra(TaskFormActivity.EXTRA_DESKRIPSI, task.deskripsi ?: "")
            intent.putExtra(TaskFormActivity.EXTRA_DEADLINE, task.deadline)
            intent.putExtra("status", task.status)
            intent.putExtra("course_id", task.courseId)
            intent.putExtra(TaskFormActivity.EXTRA_CATEGORY_ID, task.categoryId)
        }
        startActivity(intent)
    }

    companion object {
        private val API_DATETIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)
        private val DISPLAY_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale("id", "ID"))
    }
}
