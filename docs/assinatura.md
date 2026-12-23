# Assinatura do app

O Android só atualiza um app instalado por outro com a mesma assinatura. Perdeu a chave, só resta desinstalar, o que apaga os dados.

Desde a 3.0, a versão de desenvolvimento (`assembleDebug`) e a final (`assembleRelease`) usam a **mesma chave própria**: uma se instala por cima da outra sem apagar os dados.

A chave própria e a senha ficam **fora do repositório**: o arquivo em `~/.android/tanquecerto/tanquecerto.jks` e, no `gradle.properties` da pasta de usuário do Gradle (`GRADLE_USER_HOME`), as propriedades:

```properties
tanquecerto.signing.storeFile=C:/caminho/tanquecerto.jks
tanquecerto.signing.storePassword=...
tanquecerto.signing.keyAlias=tanquecerto
```

Sem elas, como no CI ou em outro computador, a versão final é montada sem assinatura e não instala, e a de desenvolvimento usa a chave padrão do Android (`~/.android/debug.keystore`), que não atualiza um app instalado com a chave própria.

## Cópias

Guardar fora do computador o `tanquecerto.jks` e a senha. Enquanto houver um aparelho com uma versão anterior à 3.0, guardar também o `debug.keystore` antigo.

## Passar um aparelho para a chave própria

Só para quem ainda tem uma versão assinada com o `debug.keystore`.

1. Atualizar por cima com uma versão que tenha o backup, assinada com a chave antiga: montar com `assembleDebug` sem as propriedades acima e instalar com `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
2. No app, **Configurações > Seus dados > Exportar backup**. Conferir que o arquivo ficou fora do app, por exemplo em Downloads.
3. Desinstalar o TanqueCerto.
4. `adb install app/build/outputs/apk/release/app-release.apk`.
5. **Configurações > Seus dados > Restaurar** e escolher o arquivo. Ligar o widget de novo na Acessibilidade.
