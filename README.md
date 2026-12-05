# Estante — Gerenciador Pessoal de Leituras (Android)

Aplicativo Android nativo desenvolvido em **Kotlin + Jetpack Compose** para gerenciar sua biblioteca pessoal de forma rápida, bonita e **offline-first**, com sincronização opcional na sua própria conta do **Google Drive**.

---

## Funcionalidades

### Biblioteca e Organização
- **Múltiplos formatos**: gerencie livros **Físicos**, **Kindle**, **Celular** e **Audiobooks** (com suporte a narrador e duração total em horas/minutos).
- **Três modos de visualização**: alterne entre **Lista**, **Grade (2 colunas)** e **Estante 3D** (prateleiras de madeira em perspectiva com bloco de páginas proporcional ao tamanho do livro).
- **Filtros combináveis**: filtre por **Ano** (seletor dinâmico baseado nas datas das suas leituras), status (*Lendo*, *Lido*, *Quero ler*, *Abandonado*), formato (*Físico*, *Kindle*, *Celular*, *Audiobook*) ou busca instantânea por título, autor ou ISBN.
- **Seção "Lendo agora"**: destaque no topo da estante com barra de progresso, percentual lido/ouvido e ações rápidas (`+ Nota` e `Marcar lido`).

### Cadastro e Identificação de Edições
- **Leitor de código de barras (CameraX + ML Kit)**: escaneie o código de barras EAN-13/ISBN na contracapa do livro para puxar a edição exata.
- **Busca por nome, autor ou ISBN**: consulta combinada com **BrasilAPI** (CBL), **Google Books** e **Open Library** (com busca parcial por prefixo e cache permanente offline das capas).
- **Cadastro e edição manual**: adicione ou edite qualquer campo, incluindo **foto da capa pela galeria** salva localmente no aparelho.

### Acompanhamento de Leitura
- **Datas automáticas e editáveis**:
  - Marcar como **Lendo** registra automaticamente a data de início de hoje.
  - Marcar como **Lido** registra a data de conclusão de hoje e completa o progresso.
  - Ambas as datas podem ser ajustadas manualmente pelo calendário.
- **Progresso editável**: barra de progressão sempre visível com edição rápida do **total de páginas** (útil para descontar notas finais/posfácio) ou **duração total do áudio**.
- **Histórico, notas e comentários**: registre progresso por página, horas/minutos ou porcentagem (`%`), adicione citações e notas ao longo da leitura, avalie de 1 a 5 estrelas e escreva um comentário geral sobre o livro.

### Compartilhamento para Redes Sociais
- **Gerador de Posts / Templates**: crie imagens em alta resolução no formato **Story (1080×1920)** ou **Miniatura (1080×540)** com prévia ao vivo.
- **Personalização completa**: fundo com capa desfocada (com controle de intensidade), cor sólida ou **PNG transparente** (para colar como adesivo sobre fotos nos Stories), cor do título, avaliação, progresso, comentário/nota no estilo *Notas*, bordas arredondadas e borda colorida.
- **Compartilhar, Copiar ou Download** direto para a galeria (`Pictures/Estante`).

### Estatísticas, Temas e Backup
- **Histórico & Estatísticas**: meta anual configurável, gráfico mensal de livros concluídos, páginas lidas (no ano e no total), tempo ouvido em Audiobooks (no ano e no total), distribuição por formato/status e atividade recente.
- **4 paletas de cores (Claro e Escuro) + Ícone dinâmico**: *Tinta & Índigo*, *Esmeralda*, *Ametista* e *Âmbar & Carvão* — o ícone do app na tela inicial muda automaticamente para combinar com a paleta escolhida.
- **Backup no Google Drive + Backup local (JSON)**:
  - Salve e restaure sua biblioteca na pasta privada (`appDataFolder`) da sua conta Google, com opção de **Backup automático** silencioso em segundo plano.
  - Exportação e importação local em arquivo `.json`.

---

## Tecnologias Utilizadas

- **Linguagem & UI**: Kotlin 2.0, Jetpack Compose, Material 3, Navigation Compose
- **Persistência local**: Room (SQLite com migrações), DataStore Preferences
- **Câmera & Código de barras**: CameraX + Google ML Kit Barcode Scanning
- **Rede & Imagens**: OkHttp, Kotlinx Serialization, Coil (com cache offline persistente)
- **Nuvem**: Google Play Services Auth (`AuthorizationClient`) + Google Drive REST API v3

---

## Como Compilar e Executar

### Requisitos
- **JDK 17+**
- **Android SDK 35** (`compileSdk = 35`, `minSdk = 26`)
- **Android Studio** (Ladybug ou mais recente) ou linha de comando via Gradle Wrapper

### Build pela linha de comando
```bash
# Rodar testes unitários
./gradlew testDebugUnitTest

# Gerar APK de debug
./gradlew assembleDebug

# Gerar APK de release otimizado (R8 + shrinkResources)
./gradlew assembleRelease
```

### Configuração do Google Drive (opcional)
Para habilitar o backup na nuvem em uma nova assinatura/projeto:
1. Crie um projeto no [Google Cloud Console](https://console.cloud.google.com/) e ative a **Google Drive API**.
2. Em **Google Auth Platform → Tela de permissão OAuth**, adicione o escopo `https://www.googleapis.com/auth/drive.appdata`.
3. Em **Clientes → Criar cliente → Android**, cadastre o pacote `com.carlos.estante` e o **SHA-1** do seu certificado de assinatura.

---

## Estrutura do Projeto

```text
app/src/main/java/com/carlos/estante/
├── data/
│   ├── backup/        # Backup JSON, GoogleDriveBackupClient e AutoDriveBackupCoordinator
│   ├── local/         # Entidades Room, BookDao, EstanteDatabase e UserPreferencesRepository
│   ├── remote/        # BookLookupService (BrasilAPI, Google Books, Open Library)
│   └── repository/    # BookRepository
├── domain/            # StatusTransitionHelper e StatsCalculator
└── ui/
    ├── components/    # BookCover, EditorialCard, badges e formatadores
    ├── detail/        # BookDetailScreen
    ├── library/       # LibraryScreen (Lista, Grade) e Bookshelf3D
    ├── manual/        # ManualBookScreen (cadastro/edição + galeria)
    ├── scanner/       # BarcodeScannerScreen (CameraX + ML Kit)
    ├── search/        # SearchBookScreen
    ├── share/         # PostGeneratorScreen e PostImageRenderer
    ├── stats/         # StatsScreen
    └── theme/         # EstanteTheme (4 paletas Claro/Escuro) e AppIconManager
```
