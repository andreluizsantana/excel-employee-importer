# Excel Employee Importer

API REST local para cadastrar funcionários em lote a partir de Excel. Valida a planilha inteira antes de abrir a transação e informa a primeira linha inválida. A aplicação só insere registros. Não oferece consulta, atualização nem exclusão via HTTP.

**Demonstração local com dados sintéticos.** A API não autentica usuários. Mantenha a porta em loopback e use apenas uma máquina e uma rede Docker de confiança. Não exponha o serviço à internet.

## Executar com Docker

Pré-requisitos para estes comandos na raiz do repositório são Docker com Compose v2, Bash, OpenSSL e curl. O primeiro build precisa de acesso à internet. Em um clone novo, gere as duas senhas uma única vez.

```bash
git clone https://github.com/andreluizsantana/excel-employee-importer.git
cd excel-employee-importer
(umask 077; set -C; printf 'DB_PASSWORD=%s\nDB_ADMIN_PASSWORD=%s\n' "$(openssl rand -hex 24)" "$(openssl rand -hex 24)" > .env)
docker compose config -q
docker compose up --build -d
docker compose logs -f api
```

Aguarde a mensagem de início do Spring Boot. Use Ctrl+C para sair dos logs. O PostgreSQL 16 fica na rede interna e grava no volume `pgdata`. O script `docker/init.sql` cria a conta da API sem privilégios de superusuário apenas no primeiro uso do volume. Editar o arquivo `.env` não altera senhas já gravadas. Para parar e preservar os dados, use `docker compose down`.

## Importar

Envie [exemplo.xlsx](exemplo.xlsx), com dois registros fictícios, como parte `file` de uma requisição `multipart/form-data`.

```bash
curl -i -F 'file=@exemplo.xlsx' http://127.0.0.1:8080/api/importar/arquivoexcel
```

**POST /api/importar/arquivoexcel** é a única operação de negócio. Com o banco vazio, o primeiro envio retorna HTTP 200.

```json
{"message":"Arquivo importado com sucesso.","importedRows":2}
```

Exemplo de HTTP 400 para um CPF incorreto na terceira linha.

```json
{"status":400,"message":"CPF inválido","code":"CPF","row":3,"field":"CPF"}
```

| HTTP | Significado |
|---|---|
| 200 | Lote confirmado. A contagem exclui cabeçalho e linhas em branco. |
| 400 | Parte ausente, arquivo inválido, CPF repetido no arquivo ou dados incorretos. Corrija o primeiro erro e reenvie. |
| 405 / 415 | Método incorreto ou requisição fora de multipart. MIME inválido da parte gera 400. |
| 409 | Violação de unicidade no banco, inclusive no reenvio do exemplo. Nenhuma atualização. |
| 413 | Arquivo ou requisição acima do limite multipart. |
| 429 | Dois processamentos já ocupam a instância. Tente mais tarde. |
| 500 / 503 | Erro interno ou falha ao abrir a transação. Em caso de perda de conexão durante a confirmação, verifique o resultado antes de repetir. |

Os campos `row` e `field` podem ser nulos para falhas sem posição conhecida. O cliente recebe mensagens sem os valores enviados. O servidor pode recusar requisições malformadas antes do tratamento REST.

## Contrato da planilha

Uma única aba XLS ou XLSX. A linha 1 contém os cinco títulos abaixo, na ordem indicada, sem colunas extras. A comparação ignora caixa e espaços externos. A linha 2 inicia os dados.

| Coluna | Título | Regra |
|---|---|---|
| A | ID | Título obrigatório. Valor ignorado, pode ficar vazio. O banco fornece a sequência. |
| B | CPF | Texto obrigatório com 11 dígitos ou máscara usual com pontos e traço. Valida os dois dígitos e rejeita sequências uniformes. Armazena apenas dígitos. |
| C | Nome | Texto obrigatório até 255 unidades UTF-16, sem controles internos. |
| D | Telefone | Texto obrigatório de até 25 caracteres, com 8 a 15 dígitos. Admite espaços, parênteses, hífens e sinal + inicial. Não verifica a existência do número. |
| E | Salário | Número ou texto não negativo com até duas casas decimais. Banco NUMERIC(19,2). |

- Use células de texto para CPF e telefone para preservar zeros. Espaços externos são removidos. Linhas totalmente vazias são ignoradas e é necessário pelo menos um funcionário.
- Exemplos de salário textual aceitos incluem `3500`, `3500.00`, `R$ 3.500,00` e `3,500.00`. Agrupamento exige separador decimal. Não use texto exponencial ou separadores ambíguos. Valores numéricos usam o conteúdo armazenado, independentemente da exibição científica. XLS usa a representação numérica binária que o POI disponibiliza. Para valores longos, use texto para evitar perda de precisão no próprio Excel.
- Fórmulas, células de erro e booleanos são rejeitados. Datas formatadas como data não servem como salário. Um número sem formato de data é indistinguível de um serial numérico. Não há execução de macros, avaliação de fórmulas nem acesso a vínculos. O importador rejeita ainda XLSX marcado com macros ou com tabela de vínculos externos. Não é um antivírus.
- O nome deve terminar em .xls ou .xlsx e não conter caminhos. A parte pode ter MIME oficial do formato, `application/octet-stream` ou MIME ausente. A assinatura e o workbook devem corresponder à extensão. Não envie arquivos criptografados.

## Execução com JDK 17

Use uma base PostgreSQL 16 **vazia e dedicada**, com permissão de criar objetos no schema public. Exporte DB_USERNAME e DB_PASSWORD pelo ambiente local. O Maven Wrapper baixa Maven 3.9.15. O arquivo .env é lido pelo Compose, não pelo Wrapper.

```bash
cd lerArquivo
export DB_URL=jdbc:postgresql://localhost:5432/lerarquivo
bash mvnw spring-boot:run
```

| Variável | Valor padrão ou finalidade |
|---|---|
| DB_URL | URL acima. Compose usa db:5432/employees. |
| DB_USERNAME / DB_PASSWORD | Obrigatórias na execução Java. Compose fixa o usuário importer. |
| DB_ADMIN_PASSWORD | Somente no serviço de banco do Compose. |
| UPLOAD_MAX_FILE / UPLOAD_MAX_REQUEST | 5MB e 6MB. Reserve espaço para o envelope multipart. |
| IMPORT_MAXROWS | Limite configurável de 1 a 10000 posições após o cabeçalho, contando lacunas. Padrão 10000. |

Para modificar limites no Compose, declare também as variáveis no ambiente do serviço api. Cada linha aceita até cinco células, totalizando até 50.005 com o cabeçalho. A pré-leitura de XLSX limita o ZIP a 256 entradas e 16 MiB expandidos. Não relaxa as proteções do POI. O modelo em memória é materializado antes do controle de linhas. Só aumente limites após medir o consumo. O contêiner da API usa até 1 GiB, com heap de até 640 MiB.

**Banco legado** — Flyway aplica V1 em esquema novo e Hibernate valida o resultado. Não habilite baseline automático nem aponte a aplicação para produção. Para dados existentes, prepare uma cópia isolada, audite CPFs normalizados repetidos, nulos, tamanhos, precisão e IDs. Planeje uma migração específica com backup, reconciliação da sequência e validação de contagens. A sequência nova avança de 50 em 50. Não há conversão automática da base antiga.

## Arquitetura e integridade

Java 17, Spring Boot 4.0.11, Spring MVC, Apache POI 5.5.1, Spring Data JPA, Flyway e PostgreSQL. O módulo Maven permanece em `lerArquivo/`.

```mermaid
flowchart LR
  A[ImportController] --> B[ExcelUpload]
  B --> C[EmployeeParser]
  C -->|dados válidos| D[ImportService]
  D --> E[EmployeeRepository]
  E --> F[(PostgreSQL)]
```

O controller coordena leitura e gravação. O parser funciona sem Spring e sem banco. A validação usa um conjunto de CPFs por arquivo. O serviço transacional grava blocos de 500, com lotes JDBC de 50 e limpeza do contexto JPA. Cada flush permanece na mesma transação. Qualquer falha de gravação desfaz o lote inteiro.

O CPF normalizado é a identidade adotada para esta demonstração. A restrição única arbitra importações concorrentes. Reenviar um lote confirmado gera conflito e não cria cópias. Não existe chave de idempotência nem suporte a múltiplos vínculos por CPF.

A API registra identificador gerado, resultado, duração e contagens a partir da entrada no controller. O contador de validados só é preenchido após validar toda a planilha. Não guarda o arquivo como documento. O multipart pode usar armazenamento temporário. Os dados persistem no PostgreSQL até intervenção do operador. Para uso real, defina acesso, TLS, retenção, descarte, tratamento dos backups e fundamento para tratamento dos dados.

## Testes

Execute dentro de `lerArquivo/`. Docker precisa estar disponível para o PostgreSQL isolado do Testcontainers. O teste unitário do parser pode rodar sozinho.

```bash
bash mvnw -Dtest=EmployeeParserTest test
bash mvnw clean verify com.github.spotbugs:spotbugs-maven-plugin:4.9.8.2:check
bash mvnw -Dtest=EmployeeImporterApplicationTests#measuresImport test
```

Veja `target/site/jacoco/index.html` e `target/surefire-reports/`. A CI para push e pull request executa verificação Maven, SpotBugs, validação do Compose e uploads HTTP em contêiner. Não há deploy. Consulte [a auditoria técnica](AUDITORIA.md) para medições, decisões e limitações.
