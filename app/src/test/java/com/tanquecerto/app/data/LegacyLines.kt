package com.tanquecerto.app.data

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** Linhas como o `VehicleStore` anterior gravava: mesma ordem, mesmo `URLEncoder`, id e números crus. */
object LegacyLines {
    fun encoded(text: String): String = URLEncoder.encode(text, StandardCharsets.UTF_8.name())

    /** Primeira versão da garagem. */
    fun sixFields(
        id: String = "a1",
        name: String = "Meu Onix",
        gasoline: Double? = 13.3,
        ethanol: Double? = 9.3,
        diesel: Double? = null,
        acceptsEthanol: Boolean = true
    ): String = listOf(
        id,
        encoded(name),
        gasoline?.toString().orEmpty(),
        ethanol?.toString().orEmpty(),
        diesel?.toString().orEmpty(),
        acceptsEthanol.toString()
    ).joinToString("|")

    /** Com marca, modelo, versão, link e categoria. */
    fun elevenFields(
        id: String = "a1",
        name: String = "Meu Onix",
        category: String = "Carro",
        imageUrl: String = "",
        acceptsEthanol: Boolean = true
    ): String = listOf(
        sixFields(id = id, name = name, acceptsEthanol = acceptsEthanol),
        encoded("Chevrolet"),
        encoded("Onix"),
        encoded("1.0 MT • 2024"),
        encoded(imageUrl),
        encoded(category)
    ).joinToString("|")

    /** Versão atual: acrescenta a foto local. */
    fun twelveFields(
        id: String = "a1",
        name: String = "Meu Onix",
        category: String = "Carro",
        imageUrl: String = "",
        photoPath: String = "",
        acceptsEthanol: Boolean = true
    ): String = elevenFields(id, name, category, imageUrl, acceptsEthanol) + "|" + encoded(photoPath)
}
