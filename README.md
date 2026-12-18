# Smart Cafe - Barista Order Board

Aplikasi Java Desktop (Swing + JDBC) untuk simulasi papan antrean pesanan kafe dan barista, disusun sesuai materi **Pemrograman Berorientasi Objek** (Swing GUI, Event Handling, Abstract Class & Interface, Thread/ExecutorService, dan JDBC DAO).

## Identitas

- **Nama**: Suci Mustika Ramadhani
- **NIM**: F1D02510093

## Mapping ke 4 Ketentuan Tugas

1. **Database & Driver (`lib/`)**
   - Menggunakan driver JDBC `mysql-connector-j-26.10.0.jar` yang diletakkan di folder `lib/`.
   - Konfigurasi proyek VS Code tersedia di `.vscode/settings.json` dan tetap kompatibel dengan import manual di **JAVA PROJECTS -> Referenced Libraries**.
2. **CRUD & DAO Transaksional (`src/dao/`)**
   - `MenuDao` dan `OrderDao` menggunakan `Connection`, `PreparedStatement`, dan `ResultSet`.
   - Operasi tulis (`createOrder`, `updateOrderStatus`, `updateOrderNotes`, `deleteOrder`) memakai transaksi eksplisit (`setAutoCommit(false)`, `commit()`, dan `rollback()` saat terjadi error).
   - `createOrder` menulis secara atomik ke tabel `orders`, `order_items`, dan `order_logs`.
3. **Pola Thread -> EDT (`src/service/CafeService.java`)**
   - Seluruh query DB dan simulasi durasi racik barista dijalankan di background thread via `ExecutorService`.
   - Pembaruan UI selalu dikembalikan ke Event Dispatch Thread melalui `SwingUtilities.invokeLater(...)`.
4. **UX State Saat Proses (`src/ui/MainFrame.java`)**
   - Saat klik **Save Order**: `saveOrderButton.setEnabled(false)` -> `saveStatusLabel.setText("Saving...")` -> eksekusi transaksi DB di worker thread -> kembali ke EDT via `SwingUtilities.invokeLater` untuk mengaktifkan tombol kembali, menampilkan status hasil/error, dan me-refresh tabel.

## Struktur Folder

```text
.
├── .vscode/
│   └── settings.json
├── database/
│   └── schema.sql
├── lib/
│   └── mysql-connector-j-26.10.0.jar
├── src/
│   ├── app/
│   │   └── Main.java
│   ├── config/
│   │   └── DbConfig.java
│   ├── dao/
│   │   ├── MenuDao.java
│   │   └── OrderDao.java
│   ├── model/
│   │   ├── MenuItem.java
│   │   ├── Order.java
│   │   ├── OrderItem.java
│   │   └── OrderStatus.java
│   ├── service/
│   │   └── CafeService.java
│   └── ui/
│       ├── MainFrame.java
│       └── OrderTableModel.java
└── README.md
```

## Setup Database (MariaDB / MySQL)

### Opsi A: Via XAMPP / phpMyAdmin
1. Jalankan service **MySQL/MariaDB** dari XAMPP Control Panel.
2. Buka `http://localhost/phpmyadmin`.
3. Pilih tab **Import**, pilih file `database/schema.sql`, lalu klik **Import / Go**.

### Opsi B: Via CLI (PowerShell / Command Prompt)
```powershell
Get-Content .\database\schema.sql -Raw | & "C:\xampp\mysql\bin\mysql.exe" -u root
```

### Konfigurasi Koneksi (`DbConfig`)
`src/config/DbConfig.java` membaca konfigurasi dengan urutan prioritas:
1. Environment variable: `SMART_CAFE_DB_HOST`, `SMART_CAFE_DB_PORT`, `SMART_CAFE_DB_NAME`, `SMART_CAFE_DB_USER`, `SMART_CAFE_DB_PASSWORD`.
2. File opsional `config.properties` di root project (`db.host`, `db.port`, `db.name`, `db.user`, `db.password`).
3. Default fallback: `localhost:3306`, database `smart_cafe`, user `root`, password kosong (`""`).

## Setup JDBC Driver di VS Code

1. Pastikan file `mysql-connector-j-26.10.0.jar` sudah berada di folder `lib/`.
2. Buka folder project di VS Code (dengan *Extension Pack for Java* terpasang).
3. Di Explorer kiri bawah, buka panel **JAVA PROJECTS**.
4. Expand project -> **Referenced Libraries** -> klik tombol `+` (**Add**).
5. Pilih `lib/mysql-connector-j-26.10.0.jar`.

## Cara Compile & Run

### Dari VS Code
Buka `src/app/Main.java`, lalu klik **Run** di atas `public static void main(String[] args)`.

### Dari Terminal (PowerShell)
```powershell
New-Item -ItemType Directory -Force -Path .\bin | Out-Null
$files = Get-ChildItem -Recurse -Filter *.java .\src | ForEach-Object { $_.FullName }
javac -encoding UTF-8 -cp "lib\mysql-connector-j-26.10.0.jar" -d .\bin $files
java -cp "bin;lib\mysql-connector-j-26.10.0.jar" app.Main
```

## Skenario Uji Singkat

1. **Create Order & UX `"Saving..."`**:
   - Isi *Customer / Table* (misal `Table 04 - Budi`), pilih menu (`Caffe Latte`), set *Quantity* `2`, isi catatan, lalu klik **Save Order**.
   - Amati tombol **Save Order** langsung nonaktif (`disabled`) dan label berubah menjadi `"Saving..."`, lalu kembali aktif setelah transaksi selesai dan baris baru muncul di tabel.
2. **Barista Queue & Thread Simulation**:
   - Pilih pesanan berstatus `QUEUED` pada tabel, lalu klik **Start Brewing**.
   - Status berubah menjadi `BREWING`, `JProgressBar` berjalan sesuai durasi racik di background thread (`baristaExecutor`), UI tetap responsif, lalu status otomatis menjadi `READY` dan tercatat di `order_logs`.
3. **Update Notes, Cancel, & Delete (CRUD)**:
   - Ubah teks di *Edit Order Notes* lalu klik **Update Notes** untuk menguji transaksi update + log.
   - Pilih pesanan dan klik **Cancel Order** (mengubah status ke `CANCELLED`) atau **Delete Order** (menghapus permanen dengan konfirmasi `JOptionPane`).
4. **Refresh Board**:
   - Ubah data langsung lewat SQL/phpMyAdmin atau jalankan ulang query, lalu klik **Refresh** di kanan atas untuk memuat ulang daftar pesanan di background thread.
5. **Uji Rollback Transaksi saat Error**:
   - Simulasikan error DB (misalnya hentikan service MySQL sementara atau uji input `menuItemId` tidak valid di DAO): `OrderDao` akan memanggil `conn.rollback()` sehingga tidak ada data parsial di `orders`, `order_items`, maupun `order_logs`, dan aplikasi menampilkan dialog error tanpa freeze.
