package local.dashboard.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import local.dashboard.domain.breedName
import org.json.JSONObject

/** [image] is null only where Android cannot decode pictures, as in unit tests. */
class Dog(val image: Bitmap?, val breed: String, val at: Long)

/** Random photos from the Dog API. The last one is kept on the device. */
class DogRepository(private val http: Http, private val store: Store, private val clock: Clock, private val decode: (ByteArray) -> Bitmap? = ::decodePhoto) {
    suspend fun cached(): Dog? = withContext(Dispatchers.IO) {
        runCatching {
            val info = JSONObject(store.read(INFO)!!.decodeToString())
            Dog(decode(store.read(PHOTO)!!), breedName(info.getString("url")), info.getLong("at"))
        }.getOrNull()
    }

    suspend fun next(): Dog {
        val url = JSONObject(http.text("https://dog.ceo/api/breeds/image/random")).getString("message")
        if (!url.startsWith("https://images.dog.ceo/")) throw LoadException("画像のURLが不正です")
        val bytes = http.bytes(url)
        return withContext(Dispatchers.IO) {
            Dog(decode(bytes), breedName(url), clock.millis()).also {
                store.write(PHOTO, bytes)
                store.write(INFO, JSONObject().put("url", url).put("at", it.at).toString().encodeToByteArray())
            }
        }
    }

    private companion object { const val INFO = "dog.json"; const val PHOTO = "dog.img" }
}

/** Shrinks big photos while decoding: they are shown about 700 pixels wide. */
private fun decodePhoto(bytes: ByteArray): Bitmap {
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
    val options = BitmapFactory.Options().apply {
        inSampleSize = 1
        while (size.outWidth / (inSampleSize * 2) >= 700 && size.outHeight / (inSampleSize * 2) >= 450) inSampleSize *= 2
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: throw LoadException("画像を読み込めません")
}
