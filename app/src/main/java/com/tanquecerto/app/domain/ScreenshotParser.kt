package com.tanquecerto.app.domain

import com.tanquecerto.app.domain.reading.ScreenLayout
import com.tanquecerto.app.domain.reading.ScreenText
import com.tanquecerto.app.domain.reading.ScreenshotText
import com.tanquecerto.app.domain.reading.Tokenizer

/**
 * Lê os preços das linhas reconhecidas em um print. Conserta o que o reconhecimento erra em volta do
 * número e entrega ao mesmo leitor da tela, cujas regras não afrouxam por causa disso.
 */
object ScreenshotParser {
    fun parse(lines: List<ScreenText>): ScreenReading {
        val texts = ScreenshotText.prepare(lines)
        // Sem árvore, a ordem dos textos veio só das posições: se elas se atropelam, como em um print
        // inclinado, não sobra nada que diga de quem é cada preço.
        if (ScreenLayout.of(Tokenizer.tokenize(texts)) == null) return ScreenReading(emptyMap())
        return ScreenParser.parse(texts)
    }
}
