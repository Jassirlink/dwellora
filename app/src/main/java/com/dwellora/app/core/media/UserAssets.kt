package com.dwellora.app.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import androidx.core.graphics.createBitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.dwellora.app.feature.design.domain.BlueprintReference
import com.dwellora.app.feature.design.domain.PlanRules
import com.dwellora.app.feature.projects.domain.ProjectAssetStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

@Singleton
class UserAssets @Inject constructor(@ApplicationContext private val context:Context):ProjectAssetStore {
    override suspend fun deleteAll(names:Set<String>)=withContext(Dispatchers.IO){names.forEach(::delete)}
    private val directory get()=File(context.filesDir,"workspace_assets").also{it.mkdirs()}
    fun file(name:String):File {require(PlanRules.safeAssetName(name));return File(directory,name)}
    fun delete(name:String) {if(PlanRules.safeAssetName(name))file(name).delete()}
    internal fun collectionCandidates():List<File> = directory.listFiles().orEmpty().filter{
        it.isFile && PlanRules.safeAssetName(it.name) && it.canonicalFile.parentFile==directory.canonicalFile
    }
    suspend fun importImage(uri:Uri,plotWidth:Float=12f,pageIndex:Int=0):BlueprintReference=withContext(Dispatchers.IO) {
        val bytes=context.contentResolver.openInputStream(uri)?.use{readLimited(it,20*1024*1024)}?:error("This file cannot be opened.")
        val bitmap=if(context.contentResolver.getType(uri)=="application/pdf" || bytes.take(4).toByteArray().contentEquals("%PDF".toByteArray())) {
            val temp=File.createTempFile("blueprint-",".pdf",context.cacheDir)
            try {
                temp.writeBytes(bytes)
                ParcelFileDescriptor.open(temp,ParcelFileDescriptor.MODE_READ_ONLY).use{fd ->
                    PdfRenderer(fd).use{renderer ->
                        require(pageIndex in 0 until renderer.pageCount){"Choose a PDF page between 1 and ${renderer.pageCount}."}
                        renderer.openPage(pageIndex).use{page ->
                            val scale=1800f/max(page.width,page.height)
                            createBitmap((page.width*scale).toInt().coerceAtLeast(1),(page.height*scale).toInt().coerceAtLeast(1)).also {
                                it.eraseColor(Color.WHITE);page.render(it,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            }
                        }
                    }
                }
            } finally {temp.delete()}
        } else {
            val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
            BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
            require(bounds.outWidth in 1..20000 && bounds.outHeight in 1..20000){"Choose a supported image up to 20,000 pixels per side."}
            var sample=1;while(max(bounds.outWidth,bounds.outHeight)/sample>2048)sample*=2
            BitmapFactory.decodeByteArray(bytes,0,bytes.size,BitmapFactory.Options().apply{inSampleSize=sample})
                ?:error("This image cannot be decoded.")
        }
        val orientation=runCatching{ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL)}
            .getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix=Matrix().apply{when(orientation){
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL->setScale(-1f,1f)
            ExifInterface.ORIENTATION_ROTATE_180->setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL->setScale(1f,-1f)
            ExifInterface.ORIENTATION_TRANSPOSE->{setRotate(90f);postScale(-1f,1f)}
            ExifInterface.ORIENTATION_ROTATE_90->setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE->{setRotate(-90f);postScale(-1f,1f)}
            ExifInterface.ORIENTATION_ROTATE_270->setRotate(-90f)
        }}
        val oriented=if(matrix.isIdentity)bitmap else Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,matrix,true)
        val flattened=createBitmap(oriented.width,oriented.height)
        Canvas(flattened).apply{drawColor(Color.WHITE);drawBitmap(oriented,0f,0f,null)}
        val name=UUID.randomUUID().toString()+".jpg"
        try {
            file(name).outputStream().use{require(flattened.compress(Bitmap.CompressFormat.JPEG,90,it)){"The image could not be saved."}}
            BlueprintReference(name,flattened.width,flattened.height,plotWidth/flattened.width)
        } catch(error:Exception){delete(name);throw error}
        finally {if(oriented!==bitmap)oriented.recycle();bitmap.recycle();flattened.recycle()}
    }
    fun readLimited(input:InputStream,limit:Int):ByteArray {
        val output=ByteArrayOutputStream();val buffer=ByteArray(16*1024);var total=0
        while(true){val size=input.read(buffer);if(size<0)break;total+=size;require(total<=limit){"This file exceeds the supported size."};output.write(buffer,0,size)}
        return output.toByteArray()
    }
}
