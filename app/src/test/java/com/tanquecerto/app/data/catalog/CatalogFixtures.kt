package com.tanquecerto.app.data.catalog

fun entry(
    brand: String = "Chevrolet",
    model: String = "Onix",
    year: String = "2024",
    version: String = "10MT HB 1.0 - 12 V M-6"
) = CatalogEntry(brand, model, year, version, 9.3, 11.4, 13.3, 16.5)
