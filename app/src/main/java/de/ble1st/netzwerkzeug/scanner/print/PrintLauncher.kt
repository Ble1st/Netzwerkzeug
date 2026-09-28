package de.ble1st.netzwerkzeug.scanner.print

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import java.io.File

/**
 * `PrintManager.print()` throws `IllegalStateException: Can print only from an activity` if the
 * `PrintManager` was obtained from an Application context — it must come from an Activity (or a
 * context wrapping one), so [print] takes the caller's context explicitly instead of this class
 * holding an injected `@ApplicationContext` one. Callers should pass `LocalContext.current` from
 * the Composable, not a ViewModel-held context.
 */
class PrintLauncher {

    fun print(context: Context, pdfFile: File, documentName: String, pageCount: Int) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val adapter = ScanPrintDocumentAdapter(pdfFile, documentName, pageCount)
        val attributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .build()
        printManager.print(documentName, adapter, attributes)
    }
}
