# Contribuindo com o Estante

Obrigado pelo interesse em contribuir com o **Estante**! Este projeto é open source sob a [Licença MIT](LICENSE) e toda ajuda é muito bem-vinda — desde correções de bugs e melhorias de acessibilidade até novas funcionalidades e traduções.

## Como configurar o ambiente

### Pré-requisitos
- **JDK 17+**
- **Android Studio** (Ladybug ou superior) ou **Android SDK 35** via linha de comando
- **Git**

### Passo a passo
1. Faça um **Fork** deste repositório e clone o seu fork:
   ```bash
   git clone https://github.com/SEU_USUARIO/Estante.git
   cd Estante
   ```
2. Crie uma branch descritiva para sua alteração:
   ```bash
   git checkout -b feat/minha-melhoria
   ```
3. Compile o projeto e rode os testes unitários antes de abrir o Pull Request:
   ```bash
   # Android
   ./gradlew testDebugUnitTest assembleDebug

   # Desktop (Linux / Windows)
   python3 -m py_compile desktop/drive_sync.py desktop/estante_mapa.py
   node --check desktop/ui/app.js
   ```

## Diretrizes para Pull Requests
- Mantenha as alterações focadas e bem escopadas (um PR por correção ou funcionalidade).
- Escreva ou atualize testes unitários quando alterar lógica de negócio (`domain/`, `data/backup/`, `data/repository/`).
- Se alterar o schema do banco Room (`BookEntity`, `ReadingHistoryEntity`, `BookCharacterEntity` ou `CharacterRelationEntity`), adicione sempre uma `Migration` explícita em `EstanteDatabase.kt` para não apagar dados dos usuários.
- Descreva claramente no PR o que mudou e, se houver mudanças visuais, inclua capturas de tela.

## Reportando Bugs ou Sugerindo Ideias
Abra uma **Issue** no GitHub descrevendo:
- Passos para reproduzir o problema (ou o caso de uso da sua sugestão);
- Versão do Android e se o aparelho estava online ou offline;
- Capturas de tela ou logs relevantes, se possível.
