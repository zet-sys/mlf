package com.example.ui.screens

// URL proyek Supabase, misal "https://abcdefghijklm.supabase.co"
// (tanpa garis miring di akhir). Lihat README-SUPABASE.md.
internal const val SUPABASE_URL = "https://fiwkybjsicdrspkoktwh.supabase.co"

// Kunci anon (publishable) dari Settings -> API di dashboard Supabase.
// Kunci ini memang untuk dipasang di aplikasi.
internal const val SUPABASE_ANON_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImZpd2t5YmpzaWNkcnNwa29rdHdoIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTg2NDgzMDAsImV4cCI6MjExNDIyNDMwMH0.E7wgKo0zCN0bhZ_9VvoPs75uzJIQP99i2SAq131Htuk"

// Link untuk tombol "Hubungi Owner" (misal "https://t.me/usernamekamu").
// Kalau kosong, tombol tidak tampil.
internal const val OWNER_CONTACT_URL = "https://wa.me/62895321308269"

// Kontak owner untuk user yang akunnya masih pending: bisa chat
// lewat WhatsApp atau Telegram. OWNER_CONTACT_URL di atas dipakai
// tombol "Hubungi Owner" (Kelola Akun > Perpanjang) dan mengarah
// ke WhatsApp yang sama.
internal const val OWNER_WHATSAPP_URL = "https://wa.me/62895321308269"
internal const val OWNER_TELEGRAM_URL = "https://t.me/Zyexe"
