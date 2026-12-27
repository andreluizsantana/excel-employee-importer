# Auditoria técnica — Excel Employee Importer

27/12/2026 · referência inicial `5980b09` · branch main · execução local.

## Resultado

A API preserva o POST multipart e a importação atômica de XLS/XLSX. O arquivo inteiro passa por validação antes de abrir uma transação. CPF normalizado identifica um cadastro, com unicidade garantida pelo PostgreSQL. O projeto é uma demonstração local, sem autenticação. Não se recomenda publicação como serviço aberto.

O checkout estava limpo. Não havia AGENTS.md físico no repositório. A análise seguiu as instruções da sessão, README, arquivos rastreados, configuração e código. O Wrapper 3.3.4 seleciona Maven 3.9.15. Java local 17.0.11. O primeiro verify executou três testes com êxito e falhou no empacotamento por cache somente leitura. Com escrita habilitada, o build original passou. As verificações posteriores usaram cache Maven gravável isolado.

## Diagnóstico, ação e prova

Severidade considera exposição e impacto no cenário local. Alto indica risco de gravação incorreta, exposição ou indisponibilidade relevante. Médio cobre falhas de diagnóstico, evolução e operação. Baixo cobre inconsistências de organização. Não houve evidência de achado crítico. Testes aqui indicados foram realizados após a mudança, exceto lacunas explicitadas. As evidências do código original são de inspeção, sem atribuir exploração ou vazamento observado.

| Grau | Origem e evidência inicial | Impacto e correção | Verificação |
|---|---|---|---|
| ALTO | ControllerLerArquivo.validarExtensao e WorkbookFactory sem comparação com o tipo declarado | Arquivo disfarçado e consumo não limitado pela estrutura. ExcelUpload verifica nome, MIME, assinatura, workbook e expansão. | Extensão divergente, caminho, MIME, arquivo truncado, 257 entradas e HTTP 413 real. |
| ALTO | pom.xml usava POI 5.2.5, anterior à verificação de entradas ZIP duplicadas descrita pelo [Apache POI](https://poi.apache.org/index.html?lang=eng). | Leituras ambíguas de OOXML. Atualizado para 5.5.1. | Dependência resolvida, uploads e regressão. Não se testou exploração. |
| ALTO | ServiceLerArquivo ignorava linha 1, usava apenas aba zero e permitia zero registros. | Perda silenciosa ou mapeamento incorreto. Contrato único e validação estrutural. | Cabeçalho trocado, aba extra, lote vazio, linha excedente e coluna extra. |
| ALTO | DataFormatter para salário, remoção livre de espaços e BigDecimal sobre texto exponencial. | Alteração de valores pela apresentação. Leitura do número original e validação decimal sem arredondar. | Escala, agrupamento, negativos, expoente textual, data, vazio e estouro de precisão. |
| ALTO | CPF validado sem normalização persistida. Funcionario sem unicidade e sem restrições de nulidade. | Duplicatas inclusive simultâneas. Validação em memória, CPF canônico e V1 com UNIQUE, NOT NULL e CHECK. | Duplicata interna, reenvio, concorrência, CHECK negativo e conflito após 500 gravações. |
| ALTO | application.properties aceitava ddl-auto=update. | Alterações implícitas e deriva entre bases. Flyway V1 e validate. | Criação em PostgreSQL 16 vazio no Testcontainers e Compose. Base anterior não migrada. |
| ALTO | Sem controle de acesso nem bind local explícito. | Escrita indevida se a aplicação for exposta. Bind local e publicação Docker apenas em 127.0.0.1. | curl local e inspeção do Compose. Usuários locais ainda podem importar. |
| ALTO | Funcionario.toString incluía nome e GlobalExceptionHandler registrava a exceção completa. | Risco de dados pessoais nos logs. Retirada a representação textual, mensagens fixas e redução do detalhe JDBC, ORM e PostgreSQL no Compose. | Erro de CPF sem valor na resposta e busca de marcadores sintéticos nos logs após conflito. |
| MÉDIO | ServiceLerArquivo capturava Exception ao salvar lotes cheios, mas não o lote final. Advice genérico convertia erros HTTP em 500. | Erros inconsistentes. Separação leitura/transação e preservação de status. | 400, 405, 409, 413, 415 e 503 reais. Rollback confirmado. |
| MÉDIO | Telefone sem regra de formato, campos sem limite prévio, fórmulas convertidas em texto. | Entrada inválida e falha tardia. Regras por campo e indicação da primeira linha inválida. | Texto longo, telefone, fórmula, booleano, número em CPF e campo obrigatório. |
| MÉDIO | Sequência de incremento 1, sem batch JDBC explícito, transação durante leitura. | Mais idas ao banco. Sequência e lote JDBC de 50, flush/clear a cada 500 e transação curta. | Contagem verificada em 100, 1.000 e 10.000 registros. Sem comparação cronometrada da versão anterior. |
| MÉDIO | Três testes H2, sem HTTP, CI ou prova em PostgreSQL. | Regressões de dialeto e integração. Testcontainers, MockMvc, JaCoCo, SpotBugs e workflow. | 33 testes, build e Compose locais. Workflow remoto não executado. |
| BAIXO | README indicava Boot 3.x, caminhos incorretos e pendências já implementadas. bin/ duplicava POM e Wrapper. | Instruções ambíguas e cópias divergentes. README refeito, bin removido e exemplo sintético novo. | Conferência de caminhos, execução Maven e envio do exemplo no Tomcat. |

## Etapas executadas

1. **Diagnóstico** — três testes originais passaram com H2 em Boot 4.0.6. Uma única rota de negócio.
2. **Exposição e dependências** — Boot 4.0.11 e POI 5.5.1, limites e logs. Três testes passaram.
3. **Parser** — extração do processamento e atualização das fixtures de cabeçalho. Três testes passaram.
4. **Persistência** — PostgreSQL 16 real e isolado com Flyway. Três testes passaram.
5. **Organização** — namespace próprio, DTOs e tratamento de erros. Build de testes limpo aprovado.
6. **Testes** — 22 casos de parser e sete de integração passaram no verify.
7. **Desempenho** — três volumes adicionais passaram. Limite de dois processamentos por instância e logs de resultado.
8. **Infraestrutura** — 32 testes passaram, Compose validado, imagem construída, UID 10001 e conta importer sem superusuário confirmados. CI e Dependabot revisados localmente.
9. **Documentação** — exemplo com duas linhas enviado por curl. Execução via spring-boot:run com IMPORT_MAXROWS=1 rejeitou o mesmo arquivo. Contrato e limitações descritos no [README](README.md).
10. **Regressão** — cenário ZIP adicional, 33 testes sem erro, falha ou salto. SpotBugs sinalizou inicialmente a exposição pelo construtor público de ImportService. Visibilidade restrita ao pacote, sem supressão. Nova execução com zero achados. Revisão de diferenças, arquivos novos, segredos e dependências.

## Evidências finais e desempenho

O comando completo em `lerArquivo/` foi `bash mvnw -B -ntp clean verify com.github.spotbugs:spotbugs-maven-plugin:4.9.8.2:check`, com propriedade de cache local. JaCoCo mediu 180/193 linhas (93,3%) e 128/162 ramos (79,0%). A suíte utiliza um PostgreSQL descartável, sem reutilizar credenciais do desenvolvedor na configuração normal.

| Linhas | Verify final | Execução isolada de measuresImport |
|---:|---:|---:|
| 100 | 108 ms | 232 ms |
| 1.000 | 413 ms | 399 ms |
| 10.000 | 1.609 ms | 1.427 ms |

Tempos entre entrada no controller e retorno do serviço, com MockMvc, POI, JaCoCo e PostgreSQL em Docker. Excluem criação da planilha, rede HTTP e inicialização. Amostras individuais, sem aquecimento controlado. Uma execução anterior de 32 testes sob GNU time -v registrou RSS máximo de 895.636 KiB para o comando de build com testes. Não representa heap exclusivo do importador nem memória por linha. O custo esperado de varrer e deduplicar n linhas é linear em tempo e memória, além do modelo POI e dos índices do banco.

Testes manuais no Tomcat em Compose produziram 200 com duas inclusões, 409 na repetição e contagem final dois. Arquivo de 5.300.000 bytes retornou 413, extensão inválida 400, GET 405 e JSON 415. Parar o banco de teste produziu 503. O teste transacional gerou conflito no registro 501 e confirmou contagem inalterada. Na disputa simultânea houve um 200 e um 409.

Foram comparadas 138 coordenadas resolvidas, incluindo testes, com versões enumeradas do [catálogo Maven do OSV](https://osv-vulnerabilities.storage.googleapis.com/Maven/all.zip) baixado localmente. Nenhuma coincidência exata. Foram também conferidas faixas sem lista de versões. Isso não cobre integralmente intervalos, plugins, imagens ou falhas não publicadas. A revisão textual de segredos no estado final não apontou tokens comuns, chaves privadas ou credenciais reais adicionadas. Não houve varredura exaustiva do histórico ou de arquivos binários antigos.

## Decisões, inventário e limites

- A estrutura continua em lerArquivo para preservar os comandos do módulo. Coordenadas Maven novas `io.github.andreluizsantana:excel-employee-importer`. O nome da tabela, colunas, sequência e entidade Funcionario foram mantidos. Alterações em classes Java e nome do JAR podem exigir ajuste em scripts locais.
- O pacote antigo com.example.lerArquivo foi substituído por io.github.andreluizsantana.importer. A aplicação principal, controller, serviço, repositório, DTOs, entidade e exceções foram adaptados. Novos ExcelUpload e EmployeeParser isolam POI da API e do banco. Não há rota de consulta, binding direto da entidade por JSON, SQL dinâmico, CORS permissivo ou Actuator.
- Alterados README.md, lerArquivo/.gitignore, pom.xml e application.properties. Criados compose.yaml, docker/init.sql, .gitignore, .env.example, Dockerfile, .dockerignore, .github/workflows/ci.yml, .github/dependabot.yml, V1__employees.sql, exemplo.xlsx e este relatório. Removidos bin/ gerado e o exemplo antigo de procedência não verificada. A remoção local não apaga o histórico.
- LerArquivoApplicationTests e as propriedades H2 deram lugar a EmployeeImporterApplicationTests, EmployeeParserTest, Sheets e application-test.properties. Saíram DevTools e H2. Entraram starter Flyway, módulo PostgreSQL, Testcontainers PostgreSQL de teste e plugin JaCoCo. SpotBugs roda por meta Maven versionada. O Wrapper foi preservado.
- O campo message e a rota continuam. O sucesso acrescenta importedRows. Erros preservam status e message e acrescentam code, row e field. Mantido HTTP 400 para validação. O contrato mais estrito exige cabeçalho completo, uma aba, CPF e telefone textuais e arquivo até 5 MiB por padrão, antes 10 MiB. Duplicatas existentes agora geram 409. Não há importação parcial.
- Validação no parser conserva posição da célula e evita duplicar regras em Bean Validation. O limite de volume e as medições sustentam o modelo em memória para demonstração. Reavaliar streaming ou Spring Batch se forem necessários volumes maiores, retomada ou filas. Um único POST documentado não justificou Swagger, servidor de métricas ou infraestrutura de usuários.
- Fluxo de dados pessoais previsto — operador fornece CPF, nome, telefone e salário para cadastro. Multipart temporário, memória da JVM, tabela funcionario e volume PostgreSQL são os pontos de tratamento. Não há compartilhamento de conteúdo por integrações da aplicação. Logs próprios contêm metadados operacionais. Não há expurgo automático, gestão de direitos ou definição de base legal. Não se afirma conformidade com a LGPD.
- O proprietário precisa confirmar CPF único por pessoa e a política de telefone antes de adoção real. Avaliar vínculos múltiplos, acesso por função, proteção de transporte, minimização, retenção, backups e migração de dados legados. Revisar a origem dos arquivos antigos no histórico antes de divulgar o repositório.
- Riscos residuais incluem memória antes da validação das dimensões, entradas XLS malformadas, concorrência entre instâncias, inferência de cadastro pelo 409 e ausência de autenticação. O limite local de duas importações começa após a resolução multipart. Não foram exercitados arquivos criptografados, macros reais, limite de expansão de 16 MiB, saturação com 429, análise de imagens ou falha durante o commit. Testes usam dados sintéticos. Não houve operação em base real, commit, push ou deploy.

## Avaliação técnica após as mudanças

Escala de 0 a 10. Os critérios são evidência de funcionamento, proteção contra falhas, repetibilidade e limitações remanescentes. As notas representam julgamento de engenharia para demonstração local.

| Dimensão | Nota | Evidência e limite |
|---|---:|---|
| Arquitetura | 8,5 | Parser independente e transação curta. Parser ainda constrói a entidade. |
| Qualidade de código | 8,5 | Tipos explícitos e SpotBugs limpo. Regras de leitura concentram boa parte das ramificações. |
| Segurança | 7,0 | Validação em camadas e loopback. Sem autenticação ou isolamento do parser em outro processo. |
| Integridade de dados | 8,5 | Conflito, concorrência e rollback comprovados. Identidade e legado exigem validação do proprietário. |
| Performance | 8,0 | 10 mil registros verificados. Sem carga sustentada ou perfil de heap. |
| Testabilidade | 9,0 | 33 testes e PostgreSQL real. Alguns casos especiais de arquivos não cobertos. |
| Documentação | 9,0 | Contrato, exemplo e execução verificados. Sem especificação legível por máquina. |
| DevOps | 8,0 | Compose e verificações locais aprovados. CI remota ainda não executada. |
| Manutenibilidade | 8,5 | Um módulo, migração e BOM. Mudanças futuras de contrato exigem sincronizar parser e documentação. |
| Portfólio | 8,5 | Evidência reproduzível de decisões, testes e limites. Falta execução pública da CI. |

## Sugestões de commits

1. `fix(import): validate Excel uploads and normalize employee data`
2. `feat(persistence): enforce atomic employee imports with PostgreSQL and Flyway`
3. `test(import): cover validation, concurrency, rollback and batch sizes`
4. `ci: verify Maven build, static analysis and Compose uploads`
5. `docs: document import contract, local setup and audit results`

Para executar localmente, siga os comandos de [inicialização e testes](README.md). Não há etapa de publicação.
