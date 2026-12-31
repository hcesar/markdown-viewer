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
`./build-aab.sh` gera o AAB assinado para o Google Play.

## CI / release automático

A cada commit na `main`, o workflow `.github/workflows/release.yml`:

1. builda o AAB assinado com a chave de upload;
2. publica uma release no GitHub com o AAB anexado;
3. se a conta de serviço estiver configurada, sobe o AAB direto para a
   trilha de **teste interno** da Play Store (API do Google Play Developer).

O `versionCode` da CI é `1000 + número da execução` e o `versionName` ganha
o número da execução no fim (ex.: `1.2.7`), para cada commit poder subir sem
colidir com o anterior. Promover do teste interno para produção continua
sendo um clique no Play Console. A primeira publicação de um app novo
precisa ser manual no Console; a API serve para as seguintes.

### Secrets (Settings → Secrets and variables → Actions)

A chave nunca entra no repo: ela vive só nos secrets.

| Secret | Valor |
| --- | --- |
| `KEYSTORE_BASE64` | a keystore de upload em base64: `base64 -w0 markdown-viewer.keystore` |
| `KEYSTORE_PASSWORD` | a senha da keystore |
| `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON` | JSON da conta de serviço do Google Play (opcional; sem ele a etapa da Play Store é pulada) |

Para ligar a Play Store: no Google Cloud, crie uma conta de serviço e baixe
a chave JSON; no Play Console, em **Usuários e permissões**, convide o email
dessa conta com permissão de release (gerenciar releases) no app. Cole o
conteúdo do JSON no secret acima.

## Privacidade e termos

- [Política de privacidade](https://hcesar.github.io/markdown-viewer/privacidade.html)
- [Termos de uso](https://hcesar.github.io/markdown-viewer/termos.html)

Contato: fhenrique@muse.ai

Da Pistache Studios. Em breve na Google Play (link da ficha aqui quando publicar).
