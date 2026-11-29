package com.dwellora.app

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.dwellora.app.core.media.UserAssets
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class BlueprintPageTest {
    @Test fun importsTheSelectedPdfPageAndRejectsMissingPages()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val source=File.createTempFile("blueprint-pages-",".pdf",context.cacheDir)
        val assets=UserAssets(context)
        var imported:String?=null
        try {
            val pdf=PdfDocument()
            try {
                listOf(Color.RED,Color.BLUE).forEachIndexed{i,color->
                    val page=pdf.startPage(PdfDocument.PageInfo.Builder(200,150,i+1).create())
                    page.canvas.drawColor(color);pdf.finishPage(page)
                }
                source.outputStream().use{pdf.writeTo(it)}
            } finally {pdf.close()}
            val reference=assets.importImage(Uri.fromFile(source),12f,pageIndex=1);imported=reference.fileName
            val bitmap=BitmapFactory.decodeFile(assets.file(reference.fileName).path)
            try {
                val color=bitmap.getPixel(bitmap.width/2,bitmap.height/2)
                assertTrue(Color.blue(color)>220);assertTrue(Color.red(color)<25)
            } finally { bitmap.recycle() }
            try {assets.importImage(Uri.fromFile(source),12f,pageIndex=2);fail("Expected page range validation")}
            catch(_:IllegalArgumentException){}
        } finally {source.delete();imported?.let(assets::delete)}
    }
}
