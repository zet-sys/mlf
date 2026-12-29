package com.example.data.remote

const val CONTACT_OWNER_EMAIL = "support@kyuurzy.com"
const val CONTACT_SUBJECT_MIN = 3
const val CONTACT_SUBJECT_MAX = 100
const val CONTACT_MESSAGE_MIN = 10
const val CONTACT_MESSAGE_MAX = 1500

enum class ContactCategory(
    val storedValue: String,
    val label: String,
) {
    PERTANYAAN("PERTANYAAN", "Pertanyaan"),
    SARAN("SARAN", "Saran"),
    BUG("BUG", "Laporan Bug"),
    LAINNYA("LAINNYA", "Lainnya");
}
