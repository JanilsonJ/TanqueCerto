# Assinatura do app

O Android só atualiza um app instalado por outro com a mesma assinatura. Perdeu a chave, só resta desinstalar, o que apaga os dados.

| Versão | Comando | Chave |
| --- | --- | --- |
| Desenvolvimento | `.\gradlew.bat assembleDebug` | `~/.android/debug.keystore`, criada pelo Android nesta máquina |
| Final | `.\gradlew.bat assembleRelease` | Chave própria do TanqueCerto |

A chave própria e a senha ficam **fora do repositório**: o arquivo em `~/.android/tanquecerto/tanquecerto.jks` e, no `gradle.properties` da pasta de usuário do Gradle (`GRADLE_USER_HOME`), as propriedades:

```properties
tanquecerto.signing.storeFile=C:/caminho/tanquecerto.jks
tanquecerto.signing.storePassword=...
tanquecerto.signing.keyAlias=tanquecerto
```

Sem elas, como no CI, a versão final é montada sem assinatura e não instala.

## Cópias

Guardar fora do computador o `tanquecerto.jks`, a senha e, enquanto houver um aparelho com a versão de desenvolvimento, o `debug.keystore`.

## Passar um aparelho para a chave própria

1. Atualizar por cima com a versão de desenvolvimento mais nova: `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
2. No app, **Configurações > Backup > Exportar tudo**. Conferir que o arquivo ficou fora do app, por exemplo em Downloads.
3. Desinstalar o TanqueCerto.
4. `adb install app/build/outputs/apk/release/app-release.apk`.
5. **Configurações > Backup > Restaurar** e escolher o arquivo. Ligar o widget de novo na Acessibilidade.
