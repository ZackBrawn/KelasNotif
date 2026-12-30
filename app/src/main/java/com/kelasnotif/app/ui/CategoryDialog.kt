package com.kelasnotif.app.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.kelasnotif.app.R
import com.kelasnotif.app.api.ApiClient
import com.kelasnotif.app.api.Category

object CategoryDialog {
    fun show(context: Context, onChanged: () -> Unit = {}) {
        val root = LayoutInflater.from(context).inflate(R.layout.dialog_categories, null)
        val recycler = root.findViewById<RecyclerView>(R.id.rv_categories)
        val etNamaBaru = root.findViewById<EditText>(R.id.et_new_category)
        lateinit var adapter: CategoryAdapter
        adapter = CategoryAdapter(
            onEdit = { category ->
                showNameDialog(context, "Ubah kategori", category.nama, "Simpan") { newName ->
                    ApiClient.updateCategory(category.id, newName) { result ->
                        result.fold(
                            onSuccess = {
                                onChanged()
                                loadInto(recycler, adapter)
                            },
                            onFailure = { e -> Toast.makeText(context, "Gagal mengubah: ${e.message}", Toast.LENGTH_LONG).show() }
                        )
                    }
                }
            },
            onDelete = { category ->
                AlertDialog.Builder(context)
                    .setTitle("Hapus kategori?")
                    .setMessage("Kategori \"${category.nama}\" akan dihapus.")
                    .setPositiveButton("Hapus") { _, _ ->
                        ApiClient.deleteCategory(category.id) { result ->
                            result.fold(
                                onSuccess = {
                                    onChanged()
                                    loadInto(recycler, adapter)
                                },
                                onFailure = { e -> Toast.makeText(context, "Gagal menghapus: ${e.message}", Toast.LENGTH_LONG).show() }
                            )
                        }
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            }
        )
        recycler.layoutManager = LinearLayoutManager(context)
        recycler.adapter = adapter
        loadInto(recycler, adapter)
        root.findViewById<Button>(R.id.btn_add_category).setOnClickListener {
            val nama = etNamaBaru.text.toString().trim()
            if (nama.isEmpty()) {
                etNamaBaru.error = "Nama kategori wajib diisi"
            } else {
                ApiClient.createCategory(nama) { result ->
                    result.fold(
                        onSuccess = {
                            etNamaBaru.text.clear()
                            onChanged()
                            loadInto(recycler, adapter)
                        },
                        onFailure = { e -> Toast.makeText(context, "Gagal menambah: ${e.message}", Toast.LENGTH_LONG).show() }
                    )
                }
            }
        }
        val dialog = AlertDialog.Builder(context)
            .setView(root)
            .setNegativeButton("Tutup") { d, _ -> d.dismiss() }
            .create()
        dialog.show()
    }

    private fun loadInto(recycler: RecyclerView, adapter: CategoryAdapter) {
        val context = recycler.context
        ApiClient.getCategories { result ->
            result.fold(
                onSuccess = { adapter.submit(it) },
                onFailure = { e -> Toast.makeText(context, "Gagal memuat kategori: ${e.message}", Toast.LENGTH_LONG).show() }
            )
        }
    }

    private fun showNameDialog(context: Context, title: String, initial: String, positiveText: String, onPositive: (String) -> Unit) {
        val editText = EditText(context).apply {
            setText(initial)
            setSelection(initial.length)
        }
        AlertDialog.Builder(context)
            .setTitle(title)
            .setView(editText)
            .setPositiveButton(positiveText) { _, _ ->
                val value = editText.text.toString().trim()
                if (value.isEmpty()) {
                    Toast.makeText(context, "Nama kategori tidak boleh kosong.", Toast.LENGTH_LONG).show()
                } else {
                    onPositive(value)
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private class CategoryAdapter(
        private val onEdit: (Category) -> Unit,
        private val onDelete: (Category) -> Unit
    ) : ListAdapter<Category, CategoryAdapter.ViewHolder>(DIFF_CALLBACK) {
        fun submit(newItems: List<Category>) {
            submitList(newItems.toList())
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
            ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_category, parent, false))

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(getItem(position))
        }

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            private val tvName: TextView = view.findViewById(R.id.tv_category_name)
            private val btnEdit: Button = view.findViewById(R.id.btn_category_edit)
            private val btnDelete: Button = view.findViewById(R.id.btn_category_delete)

            fun bind(category: Category) {
                tvName.text = category.nama
                btnEdit.setOnClickListener { onEdit(category) }
                btnDelete.setOnClickListener { onDelete(category) }
            }
        }

        companion object {
            private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<Category>() {
                override fun areItemsTheSame(oldItem: Category, newItem: Category): Boolean = oldItem.id == newItem.id
                override fun areContentsTheSame(oldItem: Category, newItem: Category): Boolean = oldItem == newItem
            }
        }
    }
}
