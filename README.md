# Estante — Gerenciador Pessoal de Leituras (Android & Desktop)

[![Licença MIT](https://img.shields.io/badge/Licen%C3%A7a-MIT-blue.svg)](LICENSE)
[![Release](https://img.shields.io/github/v/release/JoseCarlos67/Estante?label=Download&color=22C55E)](https://github.com/JoseCarlos67/Estante/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF.svg)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4.svg)](https://developer.android.com/jetpack/compose)
[![Android](https://img.shields.io/badge/Android-API%2026%2B-3DDC84.svg)](https://developer.android.com/)

Aplicativo Android nativo e **open source**, desenvolvido em **Kotlin + Jetpack Compose**, acompanhado de um **Editor Desktop (Windows & Linux)** para mapas de personagens — tudo **offline-first**, com suporte a livros físicos, Kindle, celular e audiobooks, importação do Skoob/Goodreads e sincronização automática bidirecional na sua própria conta do **Google Drive**.

## Download Rápido

Clique no botão correspondente abaixo para baixar a versão mais recente (sem precisar compilar):

<p align="center">
  <a href="https://github.com/JoseCarlos67/Estante/releases/latest/download/Estante.apk">
    <img src="https://img.shields.io/badge/Baixe_aqui-Android_(Estante.apk)-22C55E?style=for-the-badge&logo=android&logoColor=white" alt="Baixe aqui — Android (Estante.apk)" />
  </a>
  &nbsp;
  <a href="https://github.com/JoseCarlos67/Estante/releases/latest/download/Estante-Mapa.exe">
    <img src="https://img.shields.io/badge/Baixe_aqui-Windows_(Estante--Mapa.exe)-0078D6?style=for-the-badge&logo=windows&logoColor=white" alt="Baixe aqui — Windows (Estante-Mapa.exe)" />
  </a>
</p>

| Plataforma | Download | Como usar |
| :--- | :---: | :--- |
| **Android (8.0+)** | [![Baixe aqui](https://img.shields.io/badge/Baixe_aqui-APK-22C55E?style=flat-square&logo=android&logoColor=white)](https://github.com/JoseCarlos67/Estante/releases/latest/download/Estante.apk) | Baixe no celular e toque para instalar |
| **Windows (10/11)** | [![Baixe aqui](https://img.shields.io/badge/Baixe_aqui-EXE-0078D6?style=flat-square&logo=windows&logoColor=white)](https://github.com/JoseCarlos67/Estante/releases/latest/download/Estante-Mapa.exe) | Baixe e dê duplo clique — **não precisa instalar Python** *(se o Windows SmartScreen avisar na primeira execução, clique em "Mais informações → Executar assim mesmo")* |
| **Linux** | [![Código](https://img.shields.io/badge/Ver_pasta-desktop/-4F46E5?style=flat-square&logo=linux&logoColor=white)](desktop/) | Execute `./desktop/estante-mapa` (ou `./desktop/install-desktop.sh` para adicionar ao menu) |

*(Você também pode ver todas as versões e notas de lançamento na página de [**Releases**](https://github.com/JoseCarlos67/Estante/releases).)*

---

## Prévia do Aplicativo

<p align="center">
  <img src="docs/screenshots/demo.gif" alt="Demonstração do Estante" width="240" />
</p>

### Galeria de Telas

| Minha Estante | Detalhes da Edição | Mapa de Personagens | Histórico & Estatísticas | Configurações |
| :---: | :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/estante.png" alt="Minha Estante" width="180" /> | <img src="docs/screenshots/detalhes.png" alt="Detalhes da Edição" width="180" /> | <img src="docs/screenshots/mapa-personagens.png" alt="Mapa de Personagens" width="180" /> | <img src="docs/screenshots/historico.png" alt="Histórico e Estatísticas" width="180" /> | <img src="docs/screenshots/configuracoes.png" alt="Configurações" width="180" /> |

---

## Funcionalidades

### Biblioteca, Organização e Filtros
- **Múltiplos formatos**: gerencie livros **Físicos**, **Kindle**, **Celular** e **Audiobooks** (com narrador e duração total em horas/minutos).
- **Três modos de visualização**: alterne entre **Lista**, **Grade (2 colunas uniformes)** e **Estante 3D** (prateleiras de madeira em perspectiva).
- **Ordenação configurável**: ordene seu acervo por *Recentes*, *Título (A–Z)*, *Autor (A–Z)*, *Melhor nota*, *Data de conclusão* ou *Mais páginas*.
- **Filtros combináveis**: filtre por **Ano**, **Favoritos**, **Emprestados**, status (*Lendo*, *Lido*, *Quero ler*, *Abandonado*), formato ou busque instantaneamente por título, autor, ISBN, tag ou nome de quem pegou emprestado.
- **Seção "Lendo agora"**: carrossel no topo com barra de progresso, percentual lido/ouvido e ações rápidas (`+ Progresso` e `Marcar lido`).

### Cadastro e Identificação de Edições
- **Leitor de código de barras (CameraX + ML Kit)**: escaneie o código EAN-13/ISBN na contracapa para puxar a edição exata.
- **Busca paralela por nome, autor ou ISBN**: consulta simultânea em **BrasilAPI (CBL)**, **Open Library** e **Google Books** (com circuit-breaker para cota 429, cache em memória, retry automático e cache permanente offline das capas via Coil).
- **Prevenção automática de duplicatas**: impede cadastrar o mesmo livro duas vezes (comparando ISBN-10/ISBN-13 e título + autor normalizados) tanto na busca quanto no cadastro manual.
- **Cadastro e edição manual**: adicione ou edite qualquer campo, incluindo **série/saga e número do volume** e **foto da capa pela galeria** redimensionada automaticamente.

### Acompanhamento de Leitura, Séries, Notas e Empréstimos
- **Datas automáticas e editáveis**: iniciar ou concluir uma leitura preenche as datas automaticamente (ajustáveis pelo calendário).
- **Bottom Sheet editorial de progresso e notas**: registre páginas, horas/minutos ou `%` (com cálculo ao vivo da porcentagem/página equivalente) e salve citações/reflexões no mesmo fluxo limpo, além de edição rápida do **total de páginas** ou **duração total do áudio** e indicador incremental no histórico (`Página 85 → 120 (+35 págs.)`).
- **Séries / Sagas com ordem**: agrupe livros de uma mesma saga com número do volume (ex.: *Duna · #1*), acompanhe quantos livros da série já foram lidos (`2 de 3 lidos`) e filtre pela busca.
- **Histórico e Notas separados + Exportação Markdown (`.md`)**: abas independentes para **`Histórico`** e **`Notas`**, com botão para exportar todas as notas, resenha e citações em arquivo **`.md`** limpo (pronto para Obsidian, Notion ou estudos).
- **Widget "Lendo agora" na tela inicial do Android**: acompanhe seu livro atual, barra de progresso e porcentagem direto da tela inicial e toque para abrir a edição.
- **Meias estrelas (0,5 a 5,0) e Releituras**: avalie com precisão de meia estrela e inicie **releituras** preservando todo o histórico anterior.
- **Favoritos, Posse, Tags e Empréstimos**: marque livros favoritos (❤️), indique se possui na estante (*Tenho na estante*), organize com **tags personalizadas** e controle **empréstimos** com nome, data e registro rápido de devolução.

### Mapa de Personagens e Relações
- **Grafo interativo com layout hierárquico e Modo Foco**: canvas pontilhado com moldura editorial, arraste livre com repulsão em tempo real, pan & zoom focado nos dedos, **auto-organização hierárquica** limpa, **Modo Foco** (destaca as conexões do personagem selecionado), curvas Bézier suaves (tracejadas em vermelho para conflitos) e controles circulares integrados ao canvas (**Centralizar**, **Conectar** e **Novo personagem**).
- **Inspetor completo e Modo Lista**: visualize a descrição integral do personagem ao tocar no nó ou alterne para o modo Lista com busca por nome, apelido, descrição ou grupo/papel.
- **10 grupos padrão + grupos personalizados por livro**: classifique personagens entre *Protagonista*, *Antagonista*, *Aliado*, *Família*, *Mentor*, *Romance*, *Rival*, *Histórico / Filósofo*, *Facção / Grupo* e *Secundário*, ou crie **grupos personalizados com cor própria** exclusivos para cada livro.
- **Relações direcionadas ou mútuas**: conecte personagens com rótulos livres, cores por tipo (*Família*, *Romance*, *Aliado*, *Conflito*, *Outro*) e suporte a múltiplas relações entre o mesmo par sem sobreposição.
- **Reuso, JSON e PNG**: importe personagens de outro livro da mesma saga, exporte/importe mapas em **JSON**, salve o mapa como **imagem PNG na Galeria** direto no Android e sincronize tudo automaticamente no backup.

### Compartilhamento para Redes Sociais e Retrospectiva Anual
- **Gerador de Posts / Templates**: crie imagens em alta resolução no formato **Story (1080×1920)** ou **Miniatura (1080×540)** com prévia ao vivo, fundo com capa desfocada / cor sólida / **PNG transparente**, avaliação com meias estrelas, progresso e card de nota/citação.
- **Retrospectiva Anual ("Wrapped")**: gere e compartilhe um card PNG vertical (`1080×1920`) com o resumo do seu ano literário (livros lidos, páginas, horas de audiobook, nota média, ritmo diário, capas dos destaques e autores mais lidos).

### Estatísticas, Temas, Ícones Personalizáveis, CSV e Backup
- **Histórico & Estatísticas**: meta anual editável, métricas do ano e totais, gráfico mensal de leituras (com destaque para o mês atual), ritmo diário (`págs/dia`), média mensal, sequência de dias lendo (*streak*), top autores, top editoras e atividade recente.
- **Tela dedicada de Configurações**:
  - **Aparência e 4 Paletas de Cores**: alterne entre **Claro / Escuro / Sistema** e escolha entre **Terracota** (*Warm Paper & Espresso*), **Esmeralda**, **Ametista** e **E-Ink** (tema monocromático de alto contraste inspirado em leitores digitais).
  - **Ícone do Aplicativo Personalizável (3 estilos × 4 temas)**: escolha dentro do próprio app entre **Monograma `e.`** *(ícone principal da marca)*, **Estante** ou **Livro aberto** — o ícone na tela inicial do Android acompanha automaticamente o tema escolhido!
  - **Backup no Google Drive**: sincronização segura na pasta privada (`appDataFolder`) da sua conta Google com **Backup automático**, exibição do e-mail conectado, botão **Trocar conta** e mesclagem inteligente com registros de exclusão (*tombstones*), garantindo que livros, personagens ou relações apagados nunca voltem no sync.
  - **Importar / Exportar CSV (Skoob / Goodreads)**: importe sua estante sem duplicar livros existentes (com busca paralela automática de capas e páginas) ou exporte todo seu acervo para planilhas.
  - **Backup local em JSON**: exportação e restauração completa em arquivo `.json`.
  - **Sobre & Atualizações**: exibe a versão instalada e permite verificar novas versões nas Releases do GitHub.

<p align="center">
  <img src="docs/screenshots/icones-temas.png" alt="Ícones personalizáveis do Estante nos 4 temas (Terracota, Esmeralda, Ametista e E-Ink)" width="460" />
</p>

### App Desktop (Linux & Windows) — Editor de Mapa de Personagens
O projeto inclui um aplicativo desktop para **Linux e Windows** em [desktop/](desktop/) para montar e editar árvores de personagens confortavelmente com mouse e teclado no PC, 100% compatível com o formato JSON do Android:

<p align="center">
  <img src="docs/screenshots/desktop-demo.gif" alt="Demonstração do Editor Desktop de Mapa de Personagens" width="760" />
</p>

| Visão Geral (Tema Escuro) | Inspetor de Personagem & Grupos | Editor de Relações (Tema Claro) |
| :---: | :---: | :---: |
| <img src="docs/screenshots/desktop-mapa.png" alt="Editor Desktop — Visão Geral" width="320" /> | <img src="docs/screenshots/desktop-inspetor.png" alt="Editor Desktop — Inspetor de Personagem" width="320" /> | <img src="docs/screenshots/desktop-claro.png" alt="Editor Desktop — Tema Claro e Relações" width="320" /> |

- **Linux (GTK 4 + WebKit 6 nativo):**
  ```bash
  # Abrir o editor (ou passando um mapa .json já existente)
  ./desktop/estante-mapa
  ./desktop/estante-mapa caminho/para/mapa.json

  # Instalar atalho com ícone no menu de aplicativos
  ./desktop/install-desktop.sh
  ```
- **Windows (fácil para qualquer usuário — sem precisar instalar Python):**
  - **Forma mais fácil (`.exe` portátil):** baixe o `Estante-Mapa.exe` na página de **Releases** do GitHub e dê duplo clique — não precisa de Python nem de terminal!
  - **Gerar o `Estante-Mapa.exe` no Windows (1 comando):**
    ```powershell
    powershell -ExecutionPolicy Bypass -File .\desktop\build-windows-exe.ps1
    # Gera desktop\dist\Estante-Mapa.exe (executável único com ícone próprio, zero dependências para o usuário final)
    ```
  - **Rodar direto pelo código-fonte (`estante-mapa.bat`):** dê duplo clique em `desktop\estante-mapa.bat` (se o Python 3 não estiver instalado, o próprio launcher oferece a instalação automática em 1 clique via `winget`).
  - **Criar atalhos com ícone na Área de Trabalho e Menu Iniciar:**
    ```powershell
    powershell -ExecutionPolicy Bypass -File .\desktop\install-windows.ps1
    ```

Inclui ícone próprio (`.svg`, `.png` e `.ico`), **Desfazer / Refazer (`Ctrl+Z` / `Ctrl+Y`)**, **sincronização automática bidirecional com o Google Drive** (mesmo arquivo `estante-backup.json` do Android, com seletor de livros da sua estante e salvamento automático a cada 3s), a mesma física de repulsão do Android, os 10 grupos padrão + grupos personalizados por livro, exportação em **JSON** e **PNG**, além de envio em 1 clique direto para a pasta **Downloads** do celular conectado via USB (`ADB`).

---

## Tecnologias Utilizadas

- **Linguagem & UI**: Kotlin 2.0, Jetpack Compose, Material 3 (`Icons.Rounded`), Navigation Compose
- **Persistência local**: Room (SQLite com migrações `v1 → v2 → v3 → v4 → v5 → v6`), DataStore Preferences
- **Câmera & Código de barras**: CameraX + Google ML Kit Barcode Scanning
- **Rede & Imagens**: OkHttp (pool HTTP compartilhado), Kotlinx Serialization, Coil (cache offline persistente)
- **Nuvem**: Google Play Services Auth (`AuthorizationClient`) + Google Drive REST API v3

---

## Como Compilar e Executar

### Requisitos
- **Android**: **JDK 17+**, **Android SDK 35** (`compileSdk = 35`, `minSdk = 26`), **Android Studio** (Ladybug ou mais recente) ou Gradle Wrapper via terminal.
- **Desktop (Linux — código-fonte)**: **Python 3.10+** e opcionalmente GTK 4 + WebKit 6 (`python3-gobject`, `gtk4`, `webkitgtk6.0` — sem eles, abre automaticamente em modo app no Chrome/Chromium).
- **Desktop (Windows)**: nenhuma dependência usando `Estante-Mapa.exe`; para rodar do código-fonte, **Python 3.10+** (ou instalação automática via `estante-mapa.bat` com `winget`).

### Build pela linha de comando
```bash
# Rodar testes unitários
./gradlew testDebugUnitTest

# Gerar APK de debug
./gradlew assembleDebug

# Gerar APK de release otimizado (R8 + shrinkResources -> app/build/outputs/apk/release/Estante.apk)
./gradlew assembleRelease
```

### Publicando Novas Versões (GitHub Releases)
O repositório conta com um workflow automático em [`.github/workflows/release.yml`](.github/workflows/release.yml) que **só executa ao criar uma tag `v*`** (ou manualmente em *Actions → Run workflow*). Ele compila em paralelo o **`Estante.apk`** (Android) e o **`Estante-Mapa.exe`** (Windows) e publica os dois na página de Releases:
```bash
git tag v1.0.1
git push origin v1.0.1
```
*(Opcional: cadastre os secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` e `KEY_PASSWORD` em **Settings → Secrets → Actions** para assinar o APK do CI com sua keystore própria.)*

### Configuração do Google Drive (opcional)
Para habilitar o backup na nuvem em uma nova assinatura/projeto:
1. Crie um projeto no [Google Cloud Console](https://console.cloud.google.com/) e ative a **Google Drive API**.
2. Em **Google Auth Platform → Tela de permissão OAuth**, adicione o escopo `https://www.googleapis.com/auth/drive.appdata`.
3. **Para o Android:** em **Clientes → Criar cliente → Android**, cadastre o pacote `com.carlos.estante` e o **SHA-1** do seu certificado de assinatura.
4. **Para o App Desktop (Windows/Linux):** no **mesmo projeto** do Google Cloud, crie outro cliente em **Clientes → Criar cliente → App para computador (Desktop app)**, baixe o `client_secret.json` e selecione-o no botão **Google Drive** dentro do editor desktop. Como ambos os clientes pertencem ao mesmo projeto, eles compartilham automaticamente o mesmo arquivo `estante-backup.json` na pasta privada `appDataFolder`.

---

## Estrutura do Projeto

```text
app/src/main/java/com/carlos/estante/
├── data/
│   ├── backup/        # BackupManager (JSON + merge), SkoobCsvImporter (CSV import/export),
│   │                  # GoogleDriveBackupClient e AutoDriveBackupCoordinator
│   ├── local/         # Entidades Room, BookDao, CharacterDao, EstanteDatabase (v6) e UserPreferencesRepository
│   ├── remote/        # BookLookupService (BrasilAPI, Open Library, Google Books)
│   └── repository/    # BookRepository
├── domain/            # BookDuplicateMatcher, StatusTransitionHelper e StatsCalculator
├── widget/            # EstanteReadingWidgetProvider (Widget "Lendo agora" na tela inicial)
└── ui/
    ├── characters/    # CharacterMapScreen, CharacterGraphPhysics e CharacterMapPngRenderer
    ├── components/    # BookCover, EditorialCard, ProgressNoteBottomSheet, StarRatingBar e badges
    ├── detail/        # BookDetailScreen (progresso, notas, tags, empréstimos e releituras)
    ├── library/       # LibraryScreen (Lista, Grade, ordenação, filtros) e Bookshelf3D
    ├── manual/        # ManualBookScreen (cadastro/edição + galeria)
    ├── scanner/       # BarcodeScannerScreen (CameraX + ML Kit)
    ├── search/        # SearchBookScreen
    ├── settings/      # SettingsScreen (temas, paletas, ícones, Google Drive, CSV e backup JSON)
    ├── share/         # PostGeneratorScreen, PostImageRenderer e WrappedImageRenderer
    ├── stats/         # StatsScreen (meta anual, estatísticas, retrospectiva e atividade recente)
    └── theme/         # EstanteTheme (Terracota, Esmeralda, Ametista, E-Ink) e AppIconManager (3 estilos × 4 temas)

desktop/
├── estante_mapa.py          # App desktop cross-platform (GTK 4 no Linux; pywebview / Edge no Windows)
├── drive_sync.py            # Cliente OAuth 2.0 PKCE + Google Drive REST v3 (zero dependências extras)
├── estante-mapa             # Launcher Linux
├── estante-mapa.bat         # Launcher Windows (detecta .exe ou oferece instalar Python via winget)
├── build-windows-exe.ps1    # Gera Estante-Mapa.exe portátil para Windows (sem precisar de Python)
├── install-desktop.sh       # Instalador de atalho + ícone no Linux
├── install-windows.ps1      # Instalador de atalhos + ícone (.ico) no Windows
├── icons/                   # Ícones próprios (.svg, .png, .ico)
└── ui/                      # Interface interativa do editor de grafos (HTML/CSS/JS)
```

---

## Contribuindo

Contribuições são muito bem-vindas! Veja o guia em [CONTRIBUTING.md](CONTRIBUTING.md) para saber como configurar o ambiente, rodar os testes e enviar Pull Requests.

## Licença

Este projeto está licenciado sob a **Licença MIT** — veja o arquivo [LICENSE](LICENSE) para mais detalhes.
