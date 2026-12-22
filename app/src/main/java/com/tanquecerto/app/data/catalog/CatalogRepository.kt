package com.tanquecerto.app.data.catalog

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import java.io.IOException
import org.json.JSONException

class LoadedCatalog(val catalog: Catalog, val search: CatalogSearch)

/** Catálogo que vai no APK, lido uma vez por processo. */
object CatalogRepository {
    private const val ASSET_NAME = "inmetro_veiculos.json"
    private const val LOG_TAG = "CATALOG"

    private var cached: Catalog? = null

    @Volatile
    private var indexed: LoadedCatalog? = null

    /** O catálogo com o índice de busca, se já foi montado neste processo. Não bloqueia. */
    fun peek(): LoadedCatalog? = indexed

    /** Como [load], já com o índice de busca. */
    @Synchronized
    fun loadIndexed(context: Context): LoadedCatalog =
        indexed ?: load(context).let { LoadedCatalog(it, CatalogSearch(it)) }.also { indexed = it }

    /**
     * A primeira chamada lê e interpreta mais de 1 MB: cabe a quem chama fazer isso fora da thread
     * principal. Lança [IllegalStateException] se o arquivo não puder ser lido; a chamada seguinte
     * tenta de novo.
     */
    @Synchronized
    fun load(context: Context): Catalog = cached ?: read(context).also { cached = it }

    private fun read(context: Context): Catalog {
        val result = try {
            val json = context.applicationContext.assets.open(ASSET_NAME).bufferedReader().use { it.readText() }
            CatalogParser.parse(json)
        } catch (error: IOException) {
            throw IllegalStateException("Não foi possível abrir o catálogo local do PBEV.", error)
        } catch (error: JSONException) {
            throw IllegalStateException("O catálogo local do PBEV está corrompido.", error)
        }
        result.rejected.forEach { Log.w(LOG_TAG, "Registro ${it.index} rejeitado: ${it.reason}") }
        // Em desenvolvimento um registro rejeitado é defeito no arquivo e precisa aparecer.
        val debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        check(!debuggable || result.rejected.isEmpty()) {
            "Catálogo com ${result.rejected.size} registros rejeitados"
        }
        return Catalog(result.entries)
    }
}
