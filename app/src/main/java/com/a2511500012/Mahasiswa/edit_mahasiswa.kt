
package com.a2511500012.Mahasiswa

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.a2511500012.Mahasiswa.api.ApiConfig
import com.a2511500012.Mahasiswa.databinding.ActivityEditMahasiswaBinding
import com.a2511500012.Mahasiswa.model.Jurusan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import retrofit2.Response
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException

class EditMahasiswaActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "EXTRA_ID"
        const val EXTRA_NAMA = "EXTRA_NAMA"
        const val EXTRA_NIM = "EXTRA_NIM"
        const val EXTRA_JURUSAN_ID = "EXTRA_JURUSAN_ID"
    }

    private lateinit var binding: ActivityEditMahasiswaBinding
    private var mahasiswaId: String = ""
    private var daftarJurusan: List<Jurusan> = emptyList()

    private fun parseErrorMessage(response: Response<*>): String {
        return try {
            val raw = response.errorBody()?.string()
            if (raw.isNullOrEmpty()) return response.message()
            JSONObject(raw).optString("message", response.message())
        } catch (_: Exception) {
            response.message()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditMahasiswaBinding.inflate(layoutInflater)
        setContentView(binding.root)

        supportActionBar?.title = "Edit Mahasiswa"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        // Pre-fill dari Intent
        mahasiswaId = intent.getStringExtra(EXTRA_ID).orEmpty()
        binding.tvIdInfo.text = "ID: $mahasiswaId"

        binding.etNama.setText(intent.getStringExtra(EXTRA_NAMA).orEmpty())
        binding.etNim.setText(intent.getStringExtra(EXTRA_NIM).orEmpty())

        if (mahasiswaId.isEmpty()) {
            Toast.makeText(
                this,
                "ID tidak valid",
                Toast.LENGTH_SHORT
            ).show()
            finish()
            return
        }

        // Mengambil daftar jurusan dari API
        loadJurusan()

        binding.btnSimpan.setOnClickListener {
            update()
        }
    }

    private fun loadJurusan() {
        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    ApiConfig.getApiService().getDaftarJurusan()
                }

                if (response.isSuccessful) {
                    daftarJurusan = response.body()?.data.orEmpty()

                    if (daftarJurusan.isEmpty()) {
                        Toast.makeText(
                            this@EditMahasiswaActivity,
                            "Data jurusan kosong",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@launch
                    }

                    val adapter = ArrayAdapter(
                        this@EditMahasiswaActivity,
                        android.R.layout.simple_spinner_item,
                        daftarJurusan.map { it.namaJurusan }
                    )

                    adapter.setDropDownViewResource(
                        android.R.layout.simple_spinner_dropdown_item
                    )

                    binding.spinnerJurusan.adapter = adapter

                    // Memilih jurusan lama berdasarkan ID
                    val jurusanLama =
                        intent.getStringExtra(EXTRA_JURUSAN_ID).orEmpty()

                    val posisi = daftarJurusan.indexOfFirst {
                        it.id.toString() == jurusanLama
                    }

                    if (posisi >= 0) {
                        binding.spinnerJurusan.setSelection(posisi)
                    }

                } else {
                    Toast.makeText(
                        this@EditMahasiswaActivity,
                        "Gagal mengambil jurusan (${response.code()})",
                        Toast.LENGTH_SHORT
                    ).show()
                }

            } catch (e: Exception) {
                Toast.makeText(
                    this@EditMahasiswaActivity,
                    "Gagal memuat jurusan: ${e.localizedMessage}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun update() {
        val nama = binding.etNama.text.toString().trim()
        val nim = binding.etNim.text.toString().trim()

        if (nama.isEmpty() || nim.isEmpty()) {
            Toast.makeText(
                this,
                "Lengkapi nama dan NIM",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (nim.length < 8) {
            binding.etNim.error = "NIM minimal 8 karakter"
            return
        }

        if (daftarJurusan.isEmpty() ||
            binding.spinnerJurusan.selectedItemPosition < 0
        ) {
            Toast.makeText(
                this,
                "Pilih jurusan terlebih dahulu",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        // Mengambil ID berdasarkan jurusan yang dipilih
        val jurusanId = daftarJurusan[
            binding.spinnerJurusan.selectedItemPosition
        ].id.toString()

        binding.btnSimpan.isEnabled = false
        binding.btnSimpan.text = "Mengupdate..."
        binding.progressBar.visibility = View.VISIBLE

        lifecycleScope.launch {
            try {
                val body = mapOf(
                    "nama" to nama,
                    "nim" to nim,
                    "jurusan_id" to jurusanId
                )

                val response = withContext(Dispatchers.IO) {
                    ApiConfig.getApiService()
                        .updateMahasiswa(mahasiswaId, body)
                }

                if (response.isSuccessful && response.body()?.status == true) {
                    Toast.makeText(
                        this@EditMahasiswaActivity,
                        "Diupdate",
                        Toast.LENGTH_SHORT
                    ).show()

                    setResult(RESULT_OK)
                    finish()

                } else {
                    val code = response.code()

                    val msg = if (response.body() != null) {
                        response.body()?.message ?: response.message()
                    } else {
                        parseErrorMessage(response)
                    }

                    Toast.makeText(
                        this@EditMahasiswaActivity,
                        "Gagal ($code): $msg",
                        Toast.LENGTH_LONG
                    ).show()
                }

            } catch (e: SocketTimeoutException) {
                Toast.makeText(
                    this@EditMahasiswaActivity,
                    "Timeout — periksa IP & port",
                    Toast.LENGTH_LONG
                ).show()

            } catch (e: IOException) {
                Toast.makeText(
                    this@EditMahasiswaActivity,
                    "Gagal terhubung (${e.localizedMessage})",
                    Toast.LENGTH_LONG
                ).show()

            } catch (e: HttpException) {
                Toast.makeText(
                    this@EditMahasiswaActivity,
                    "Kesalahan HTTP (${e.code()})",
                    Toast.LENGTH_LONG
                ).show()

            } catch (e: Exception) {
                Toast.makeText(
                    this@EditMahasiswaActivity,
                    "Terjadi kesalahan (${e.localizedMessage})",
                    Toast.LENGTH_LONG
                ).show()

            } finally {
                binding.btnSimpan.isEnabled = true
                binding.btnSimpan.text = "UPDATE"
                binding.progressBar.visibility = View.GONE
            }
        }
    }
}
