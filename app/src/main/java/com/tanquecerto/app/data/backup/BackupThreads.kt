package com.tanquecerto.app.data.backup

import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * Do processo, porque a gravação continua depois que a tela fecha. Sem fila única: um arquivo na nuvem
 * que demora a responder não pode segurar os outros pedidos.
 */
val backupThreads: Executor = Executors.newCachedThreadPool()
