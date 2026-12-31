# Markdown Viewer

Visualizador Android de arquivos `.md`, leve (APK de ~21 KB), sem internet,
sem conta, sem rastreamento.

## O que faz

- Associa-se a `.md` / `.markdown`: tocar num arquivo em outro app oferece
  abrir com **Markdown** (intent VIEW por `text/markdown` e por extensão,
  `content://` e `file://`).
- Botão **Abrir** com seletor de arquivos do sistema.
- Recebe texto/arquivo compartilhado (SEND).
- Renderiza: títulos (ATX e setext), negrito/itálico/riscado, código inline,
  blocos de código com destaque básico, listas, checkboxes, tabelas,
  citações, links, imagens locais relativas ao arquivo, linha horizontal.
- Tema claro/escuro acompanhando o sistema.
- `A−` / `A+` ajustam o tamanho da fonte (fica salvo); pinça dá zoom.
- Links externos abrem no navegador.

## Build

`./build.sh` — sem Gradle: aapt2 + javac + d8 + zipalign + apksigner,
usando o toolchain em `~/workspace/tools` (JDK 17 em `tools/android/jdk`,
build-tools 36, plataforma android-36, bundletool em `tools/`).

A chave de assinatura é `markdown-viewer.keystore` (não versionada; senha fora do repo,
passada em `KEYSTORE_PASSWORD`). Guarde-a: atualizar o app por cima exige a mesma chave.

Pacote: `app.mdviewer`, versão 1.2, minSdk 26, targetSdk 36.
`./build-aab.sh` gera o AAB assinado para o Google Play; o pacote de
publicação (ficha, gráficos, declarações, testadores) está em `play-store/`.

## Privacidade e termos

- [Política de privacidade](https://hcesar.github.io/markdown-viewer/privacidade.html)
- [Termos de uso](https://hcesar.github.io/markdown-viewer/termos.html)

Contato: fhenrique@muse.ai

Da Pistache Studios. Em breve na Google Play (link da ficha aqui quando publicar).
