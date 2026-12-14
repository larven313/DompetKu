# Panduan CI/CD & Auto-Update Android SakuLokal

Pipeline CI/CD sudah disiapkan di `.github/workflows/` tanpa mengorbankan privasi **100% offline** (aplikasi SakuLokal tetap tidak memiliki izin `INTERNET`).

## 1. Buat Keystore Rilis Sekali Saja
Jalankan perintah berikut di komputer Anda untuk membuat keystore rilis (jangan pernah commit file `.jks` ke Git):

```bash
keytool -genkey -v -keystore sakulokal-release.jks \
  -keyalg RSA -keysize 2048 -validity 10000 -alias sakulokal
```

Konversi file keystore ke Base64:
- **Linux/macOS**: `base64 -w 0 sakulokal-release.jks` (macOS: `base64 -i sakulokal-release.jks | tr -d '\n'`)
- **Windows PowerShell**: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("sakulokal-release.jks"))`

## 2. Tambahkan GitHub Repository Secrets
Buka **Settings -> Secrets and variables -> Actions** di repo GitHub Anda, lalu tambahkan:
- `RELEASE_KEYSTORE_BASE64`: hasil Base64 file `.jks`
- `KEYSTORE_PASSWORD`: kata sandi keystore
- `KEY_ALIAS`: `sakulokal`
- `KEY_PASSWORD`: kata sandi key

## 3. Pilih Cara Auto-Update di HP Android

### Opsi A: Tanpa Akun Play Store (via GitHub Releases + Obtainium)
1. Setiap `git push` ke `main`, workflow `android-release.yml` otomatis membuat APK bertanda tangan baru dengan `versionCode` naik otomatis dan mengunggahnya ke **GitHub Releases**.
2. Pasang aplikasi open-source **Obtainium** di HP Android Anda.
3. Tambahkan URL repo GitHub Anda ke Obtainium -> aktifkan pengecekan latar belakang. Saat ada perubahan kode baru, Obtainium otomatis mengunduh APK terbaru dan memunculkan pembaruan (cukup 1 ketukan, atau otomatis penuh jika memakai Shizuku).

### Opsi B: Update Latar Belakang Penuh (via Google Play Internal Testing)
1. Buat aplikasi di Google Play Console (cukup jalur *Internal Testing*, tidak perlu rilis ke publik).
2. Buat Service Account JSON di Play Console dan simpan isinya ke GitHub Secret `PLAY_STORE_SERVICE_ACCOUNT_JSON`.
3. Tambahkan email Anda sebagai *Internal Tester*. Setiap `git push` ke `main`, Google Play Store di HP otomatis mengunduh dan memperbarui SakuLokal di latar belakang.
