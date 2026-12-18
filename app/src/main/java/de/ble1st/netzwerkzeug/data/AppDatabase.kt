package de.ble1st.netzwerkzeug.data

import android.content.Context
import android.os.Looper
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import de.ble1st.netzwerkzeug.audit.AuditDao
import de.ble1st.netzwerkzeug.audit.AuditRunEntity
import de.ble1st.netzwerkzeug.log.TLog
import de.ble1st.netzwerkzeug.scanner.data.ScannedDocumentEntity
import de.ble1st.netzwerkzeug.scanner.data.ScannedPageEntity
import de.ble1st.netzwerkzeug.scanner.data.ScannerDao
import de.ble1st.netzwerkzeug.tools.data.CaRootDao
import de.ble1st.netzwerkzeug.tools.data.CaRootEntity
import de.ble1st.netzwerkzeug.tools.data.NetworkHostDao
import de.ble1st.netzwerkzeug.tools.data.NetworkHostEntity
import de.ble1st.netzwerkzeug.tools.data.SavedTargetDao
import de.ble1st.netzwerkzeug.tools.data.SavedTargetEntity
import de.ble1st.netzwerkzeug.tools.data.VaultDao
import de.ble1st.netzwerkzeug.tools.data.VaultEntryEntity
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/**
 * Eine einzige, mit SQLCipher verschlüsselte Datenbank für alles, was die App speichert: Scan-Verlauf
 * des Netzwerks, Favoriten-Ziele, die eigene Root-CA (samt privatem Schlüssel!), den Vault, die
 * gescannten Dokumente und die Berichte des Sicherheits-Checks. In Connectias waren das drei unverschlüsselte Datenbanken.
 *
 * Die Vault-Passwörter sind darin zusätzlich einzeln mit einem nicht exportierbaren Keystore-Schlüssel
 * verschlüsselt ([de.ble1st.netzwerkzeug.tools.crypto.VaultKeyProvider]).
 */
@Database(
    entities = [
        NetworkHostEntity::class,
        SavedTargetEntity::class,
        CaRootEntity::class,
        VaultEntryEntity::class,
        ScannedDocumentEntity::class,
        ScannedPageEntity::class,
        AuditRunEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun networkHostDao(): NetworkHostDao
    abstract fun savedTargetDao(): SavedTargetDao
    abstract fun caRootDao(): CaRootDao
    abstract fun vaultDao(): VaultDao
    abstract fun scannerDao(): ScannerDao
    abstract fun auditDao(): AuditDao

    companion object {
        private const val TAG = "Database"
        private const val DATABASE_NAME = "netzwerkzeug.db"

        /** Vault-Einträge bekommen URL, Notizen, Kategorie und Ablaufdatum dazu. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vault_entries ADD COLUMN url TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vault_entries ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vault_entries ADD COLUMN category TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vault_entries ADD COLUMN expiresAtMillis INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        /** Öffnen ist teuer (Keystore + SQLCipher-KDF) – die App wärmt sie beim Start im Hintergrund an. */
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: create(context.applicationContext).also { instance = it }
        }

        private fun create(context: Context): AppDatabase {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                TLog.w(TAG, "Datenbank wird auf dem Main-Thread geöffnet (Anwärmen noch nicht fertig)")
            }
            val started = System.nanoTime()
            System.loadLibrary("sqlcipher")
            val passphrase = DatabaseKeyStore(context).getOrCreatePassphrase(context.getDatabasePath(DATABASE_NAME))
            // Die Factory hält das Array für jede neue Verbindung – nicht nachträglich überschreiben.
            return Room.databaseBuilder(context, AppDatabase::class.java, DATABASE_NAME)
                .openHelperFactory(SupportOpenHelperFactory(passphrase))
                .addMigrations(MIGRATION_1_2)
                .build()
                .also { TLog.i(TAG, "Datenbank bereit in ${(System.nanoTime() - started) / 1_000_000} ms") }
        }
    }
}
