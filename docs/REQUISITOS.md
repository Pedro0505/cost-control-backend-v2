# Cost Control v2 — Requisitos e Regras de Negócio

> Documento gerado a partir da leitura do código-fonte (`src/main/java/pedro/cost/control`).
> Descreve **o comportamento atual** do sistema: cada endpoint, suas pré-condições, fluxo principal, fluxos alternativos e erros.
> A seção 9 registra as correções aplicadas aos pontos de atenção levantados na primeira versão deste documento.
>
> Versionamento do banco (Flyway): [`docs/MIGRATIONS.md`](MIGRATIONS.md)
>
> Diagrama visual correspondente: [`docs/diagrama/regras-de-negocio.png`](diagrama/regras-de-negocio.png)

---

## Sumário

1. [Visão geral](#1-visão-geral)
2. [Ordem de criação — o que cada parte precisa](#2-ordem-de-criação--o-que-cada-parte-precisa)
3. [Convenções gerais](#3-convenções-gerais)
4. [Modelo de dados e restrições](#4-modelo-de-dados-e-restrições)
5. [Autenticação e usuário](#5-autenticação-e-usuário)
6. [Contratos de trabalho](#6-contratos-de-trabalho)
7. [Rendas, balanço mensal e custos](#7-rendas-balanço-mensal-e-custos)
8. [Cartão de crédito](#8-cartão-de-crédito)
9. [Histórico de correções](#9-histórico-de-correções)
10. [Matriz endpoint × erros](#10-matriz-endpoint--erros)

---

## 1. Visão geral

API REST (Spring Boot, Java 21, MySQL / H2 em teste) de controle financeiro pessoal. Cada usuário gerencia:

| Domínio | O que representa |
|---|---|
| **Usuário** | Conta com e-mail, username e senha; autenticação por JWT. |
| **Contrato de trabalho** | Vínculo **CLT** (salário fixo) ou **PJ** (valor/hora) com período de vigência. |
| **Renda (Income)** | Entrada de dinheiro em uma data, sempre vinculada ao contrato ativo nessa data. |
| **Balanço mensal (MonthlyBalance)** | "Mês aberto" (ano + mês) do usuário; criado automaticamente pela primeira renda do mês. |
| **Horas PJ (PjMonthlyWork)** | Dias úteis trabalhados num mês para um contrato PJ; criado junto com a renda PJ. |
| **Custo (Cost)** | Despesa de um mês: valor **fixo** ou **percentual** da renda do mês; pode ser recorrente e pago/não pago. |
| **Resumo financeiro** | Renda total − custos do mês = saldo. |
| **Despesa de cartão (CreditCardExpense)** | Linha de fatura importada de CSV, classificada por categoria. |
| **Mapeamento de descrição (DescriptionMapping)** | Regra regex ordenada que classifica ou ignora linhas da fatura. |

Todos os dados (exceto o cadastro de usuário) são **isolados por usuário**: toda consulta, alteração e exclusão filtra pelo `userId` extraído do token. Recursos de outro usuário se comportam como "não encontrados".

---

## 2. Ordem de criação — o que cada parte precisa

```
Cadastro de usuário ─► Login (token JWT) ─► todas as demais rotas
                                   │
            ┌──────────────────────┴─────────────────────────┐
            ▼                                                ▼
   FLUXO FINANCEIRO                                 FLUXO CARTÃO DE CRÉDITO
   Contrato (CLT ou PJ)                             (opcional) Mapeamentos de descrição
        │  precisa existir ativo na data da renda        │  (manual ou POST /defaults)
        ▼                                                 ▼
   Renda ──cria──► Balanço mensal (se não existe)    Upload de fatura CSV (ano/mês)
        │  ├─(PJ)─► Horas PJ do mês                       │
        │  └─────► recalcula custos % do mês              ▼
        │  (editar contrato/renda também recalcula)
        ▼                                            Consultas / gráficos / percentuais
   Custos do mês  (exigem balanço mensal E renda)         │
        │                                                 ▼
        ▼                                            Reprocessar descrições
   Resumo financeiro do mês (exige renda)           (após alterar mapeamentos)
   Importação de custos recorrentes
   (exige balanço E renda no mês de destino)
```

| Para criar/usar… | É preciso ter antes |
|---|---|
| Qualquer rota fora de `/auth/register` e `/auth/login` | Token JWT válido (login). |
| Contrato | Usuário autenticado. Não pode sobrepor nenhum contrato ativo (CLT ou PJ). Se o período cruzar um contrato **excluído** com dados, é preciso escolher `REUSE` ou `DISCARD`. |
| Editar/excluir contrato | Contrato ativo do usuário. Editar recalcula rendas automáticas e custos percentuais; excluir é lógico (esconde rendas e custos). |
| Renda | Contrato **ativo (não excluído) na data de referência** e do **mesmo tipo** informado; para PJ: dias úteis entre 1 e 31 e nenhum registro de horas no mês. |
| Editar renda | Renda visível do usuário; a nova data fica no mesmo mês e dentro do contrato. Recalcula os custos percentuais do mês. |
| Balanço mensal | Não é criado diretamente — nasce com a primeira renda do mês. |
| Custo (criar/editar) | Balanço mensal do mês **e** ao menos uma renda no mês — **regra de negócio**: um custo só é criado em mês com renda. Se a renda for excluída depois, os custos continuam visíveis e editáveis (os percentuais ficam em zero). |
| Custo (excluir) | Apenas o custo do usuário (funciona mesmo se as rendas do mês tiverem sido excluídas). |
| Resumo financeiro | Ao menos uma renda no mês. |
| Importar/prever recorrentes | Origem ≠ destino; balanço mensal **e** renda no mês de destino. |
| Upload de fatura | Arquivo CSV, mês 1–12, ano entre 2000 e o ano seguinte ao corrente. Mapeamentos são opcionais (sem eles tudo vira "Outros"). |
| Relatórios de cartão | Faturas importadas (sem dados → listas vazias). |
| Carregar mapeamentos padrão | Usuário sem nenhum mapeamento. |

---

## 3. Convenções gerais

### 3.1 Autenticação
- **RN-AUTH-01** — Rotas públicas: `/api/v2/auth/register`, `/api/v2/auth/login`, `/swagger-ui/**`, `/swagger-ui.html`, `/api-docs/**`. Todas as demais (inclusive `/api/v2/auth/me`) exigem autenticação.
- **RN-AUTH-02** — Token enviado em `Authorization: Bearer <jwt>`.
- **RN-AUTH-03** — Sessão *stateless*; CSRF desabilitado; CORS libera qualquer origem, cabeçalho e método, com credenciais.
- **RN-AUTH-04** — Sem cabeçalho, cabeçalho sem prefixo `Bearer `, token malformado, assinatura inválida ou expirado → requisição segue **não autenticada** → rota protegida responde **401**.
- **RN-AUTH-05** — O token só autentica se o `subject` (id do usuário) for igual ao id do usuário encontrado pelo claim `email` e o token não estiver expirado.

### 3.2 Formato de erro
Erros retornam:
```json
{ "message": "texto", "status": 404, "timestamp": 1731600000000 }
```

| Situação | HTTP |
|---|---|
| Corpo da requisição inválido (Bean Validation) | 400 — `message` = `"campo: mensagem; campo: mensagem"` (ordem alfabética) |
| `BadRequestException` | 400 |
| Falha de autenticação no login | 401 — `"E-mail ou senha inválidos"` |
| `NotFoundException` / `ResourceNotFoundException` | 404 |
| `ConflictException` | 409 |
| Parâmetro obrigatório ausente / tipo inválido / JSON malformado (tratamento padrão do Spring) | 400 |
| Qualquer outra exceção | 500 — `"Ocorreu um erro inesperado, tente novamente mais tarde"` |

### 3.3 Paginação
Endpoints paginados recebem `page` (base 0) e `size`, ambos obrigatórios, e retornam o objeto `LegacyPageResponse`: `content`, `pageable`, `totalPages`, `totalElements`, `last`, `first`, `size`, `number`, `sort`, `numberOfElements`, `empty`.

### 3.4 Valores monetários
- **RN-MON-01** — Percentuais são aplicados como `base × percentual ÷ 100`, arredondando **apenas o resultado final** para 2 casas com `HALF_EVEN` (bancário). Ex.: 12,5% de 10.000 = 1.250,00.
- **RN-MON-02** — Valores persistidos com precisão 15,2 (custos, rendas, contratos) e 10,2 (despesas de cartão); percentual de custo com 5,2.

### 3.5 Validação de entrada
- **RN-VAL-01** — Os corpos JSON de cadastro, login, contratos, rendas e custos são validados com Bean Validation (`@Valid`) antes de chegar ao serviço. Violações retornam **400** listando os campos. As regras de cada campo estão descritas em cada endpoint.
- **RN-VAL-02** — Os mapeamentos de descrição são validados no serviço (mensagens específicas, ver seção 8).

---

## 4. Modelo de dados e restrições

| Entidade | Campos principais | Restrições |
|---|---|---|
| `users` | id, email, username, password (BCrypt) | email **único**, username **único**, todos obrigatórios |
| `employment_contract` (herança JOINED) | id, init_date, end_date (nulo = em aberto), contract_type (`CLT`/`PJ`), user, deleted_at (nulo = ativo) | init_date obrigatório |
| `employment_contract_clt` | gross_salary, net_salary | ambos obrigatórios |
| `employment_contract_pj` | hourly_rate | obrigatório |
| `pj_monthly_work` | reference_month, reference_year, business_days, contrato | único por (contrato, mês, ano) |
| `monthly_balance` | reference_month, reference_year, user | único por (mês, ano, usuário) |
| `income` | amount, description, reference_date, contrato, monthly_balance, user, manual_amount | amount, description, reference_date, balanço obrigatórios |
| `cost` | amount, percentage, calculation_type (`FIXED`/`PERCENTAGE`), description, paid, is_recurrent, monthly_balance, user, archived_contract_id (nulo = visível) | todos obrigatórios, exceto archived_contract_id |
| `credit_card_expense` | raw_description, normalized_description (nulo = ignorada), amount, invoice_reference_month/year, expense_date, is_installment, user | todos exceto normalized_description obrigatórios |
| `description_mapping` | pattern (≤500), normalized_value, type (`CLASSIFY`/`IGNORE`), sort_position, user | único por (usuário, posição) |

---

## 5. Autenticação e usuário

### RF-01 — Cadastrar usuário · `POST /api/v2/auth/register` (público)

**Entrada (JSON):**
| Campo | Regra |
|---|---|
| `email` | obrigatório, formato de e-mail válido |
| `username` | obrigatório, não vazio |
| `password` | obrigatório, mínimo 6 caracteres |

**Fluxo principal**
1. Valida o corpo (RN-VAL-01).
2. Verifica se o e-mail já existe.
3. Verifica se o username já existe.
4. Criptografa a senha com BCrypt e salva.
5. **201 Created** sem corpo.

| Condição | Resultado |
|---|---|
| Corpo inválido | **400** com os campos inválidos |
| E-mail já cadastrado | **409** `"Email já cadastrado"` |
| Username já cadastrado | **409** `"Username já cadastrado"` |

**Regras**
- **RN-USR-01** — E-mail é a identidade de login e deve ser único.
- **RN-USR-02** — Username deve ser único.
- **RN-USR-03** — A senha nunca é armazenada em texto puro.

---

### RF-02 — Login · `POST /api/v2/auth/login` (público)

**Entrada:** `email` (obrigatório), `password` (obrigatório).

**Fluxo principal**
1. Autentica e-mail + senha (comparação BCrypt).
2. Gera JWT HMAC: `sub` = id do usuário, claim `email`, `iat` = agora, `exp` = agora + **24 horas**, assinado com `jwt.secret` (Base64).
3. **200** `{ "token": "<jwt>" }`.

| Condição | Resultado |
|---|---|
| Campo vazio | **400** |
| E-mail inexistente ou senha errada | **401** `"E-mail ou senha inválidos"` (mesma mensagem nos dois casos, para não revelar quais e-mails existem) |

---

### RF-03 — Dados do usuário logado · `GET /api/v2/auth/me` (autenticado)

| Condição | Resultado |
|---|---|
| Token válido | **200** `{ "email", "username" }` |
| Sem token / token inválido | **401** |

---

## 6. Contratos de trabalho

### Regras gerais de contrato
- **RN-CTR-01** — Tipos: **CLT** (salário bruto e líquido) e **PJ** (valor por hora).
- **RN-CTR-02** — Um contrato é **ativo** numa data D quando `init_date ≤ D` e (`end_date` nulo **ou** `D ≤ end_date`).
- **RN-CTR-03** — `end_date` nulo significa contrato **em aberto** (sem data de término). A data final é opcional para CLT e PJ.
- **RN-CTR-04** — A data final, quando informada, não pode ser anterior à inicial.
- **RN-CTR-05** — **Encerramento automático**: um contrato do usuário em aberto que começou **antes** do novo recebe `end_date` = **último dia do mês anterior** ao início do novo contrato.
  - Ex.: aberto desde 01/01/2026; novo começa em 15/05/2026 → o aberto termina em 30/04/2026.
  - Se o contrato aberto começou **no mesmo mês** do novo, não há como encerrá-lo antes do novo → conflito (RN-CTR-06).
  - Se o contrato aberto começa na mesma data ou depois do novo, ele **não** é alterado.
- **RN-CTR-06** — **Sem sobreposição**: o período do novo contrato não pode se cruzar com o de **nenhum** contrato do usuário (CLT ou PJ). A comparação usa os períodos completos (inclusive quando o novo "envolve" um existente) e trata data final nula como "sem fim". Contratos que serão encerrados pela RN-CTR-05 são comparados já com a nova data final.
- **RN-CTR-07** — Criação atômica: encerramento do contrato anterior e criação do novo acontecem na mesma transação. Criações simultâneas do mesmo usuário são serializadas (trava na linha do usuário).
- **RN-CTR-08** — Um contrato em aberto **só é encerrado automaticamente** se não tiver rendas depois da data de encerramento; caso contrário → **409**.
- **RN-CTR-09** — **Exclusão é lógica (soft delete):** o contrato recebe `deleted_at`. Suas rendas e os custos dos meses que ele cobre **não são apagados**, mas deixam de aparecer em **todos** os GETs e cálculos:
  - rendas do contrato excluído ficam fora das listagens, do total de renda do mês, do resumo financeiro e dos períodos disponíveis;
  - custos de meses que o contrato cobria e que **nenhum outro contrato ativo** cobre ficam "arquivados" com o contrato (`archived_contract_id`) e somem das listagens, do resumo e da importação.
  - Contrato excluído sem nenhuma renda nem custo a arquivar é apagado de vez.
- **RN-CTR-10** — **Aviso ao recriar o período:** criar (ou editar) um contrato cujo período cruza o de um contrato excluído que ainda guarda dados retorna **409** com `code = "DELETED_CONTRACT_DATA"`, a lista desses contratos (quantidade de rendas e custos) e as opções. O cliente repete a requisição com `?deletedDataAction=`:
  - **`DISCARD`** — apaga definitivamente as rendas, horas PJ e custos arquivados do contrato excluído, e o próprio contrato.
  - **`REUSE`** — move para o novo contrato as rendas do excluído que caem no período do novo (com suas horas PJ) e desarquiva os custos dos meses cobertos. Em seguida **tudo é recalculado** (RN-REN-12). Só é permitido entre contratos do **mesmo tipo**; se o contrato excluído ficar sem dados, ele é apagado de vez.
- **RN-CTR-11** — **Edição recalcula tudo:** alterar o valor do contrato (valor/hora ou salário) recalcula as rendas automáticas dele e, por consequência, os custos percentuais, o total e o saldo dos meses afetados (RN-REN-12).
- **RN-CTR-12** — Na edição, o novo período deve continuar contendo todas as rendas do contrato e não pode cruzar outro contrato ativo. Não há encerramento automático na edição. O tipo (CLT/PJ) não muda: cada tipo tem seu endpoint.

### RF-04A — Buscar contrato · `GET /api/v2/contracts/{id}`

| Condição | Resultado |
|---|---|
| Contrato ativo do usuário | **200** `{ id, initDate, endDate, contractType, hourlyRate, grossSalary, netSalary }` |
| Inexistente, de outro usuário ou excluído | **404** `"Contrato não encontrado"` |

### RF-04 — Listar contratos · `GET /api/v2/contracts?page=&size=`

**Fluxo:** **200** com página de `{ id, initDate, endDate, contractType, hourlyRate, grossSalary, netSalary }` dos contratos **não excluídos** do usuário, ordenada por `initDate` e `endDate` **decrescentes**. Para CLT, `hourlyRate` = nulo; para PJ, `grossSalary`/`netSalary` = nulos.

| Condição | Resultado |
|---|---|
| `page` ou `size` ausente | **400** |
| Usuário sem contratos | **200** com página vazia |

### RF-05 — Criar contrato PJ · `POST /api/v2/contracts/employment/pj`

**Entrada:**
| Campo | Regra |
|---|---|
| `hourlyRate` | obrigatório, > 0 |
| `contractInitDate` | obrigatório |
| `contractEndDate` | opcional (nulo = em aberto) |
| `?deletedDataAction` (query) | opcional, `REUSE` ou `DISCARD` — só necessário após o aviso da RN-CTR-10 |

**Fluxo principal (transacional)**
1. Valida o corpo (RN-VAL-01) e as datas (RN-CTR-04).
2. Trava os contratos do usuário (RN-CTR-07).
3. Para cada contrato ativo: aplica RN-CTR-05 (marca para encerrar) e RN-CTR-06 (sobreposição).
4. Confere se os contratos a encerrar não têm rendas depois do encerramento (RN-CTR-08).
5. Procura contratos excluídos com dados no período; sem `deletedDataAction` → aviso 409 (RN-CTR-10).
6. Encerra os contratos marcados e salva o novo contrato.
7. Aplica `DISCARD` ou `REUSE` (com recálculo) aos dados dos contratos excluídos.
8. **201 Created**.

| Condição | Resultado |
|---|---|
| Campo obrigatório ausente ou valor ≤ 0 | **400** |
| Data final anterior à inicial | **400** `"A data final do contrato não pode ser anterior à data inicial"` |
| Sobrepõe contrato ativo | **409** `"Já existe um contrato {CLT\|PJ} ativo para essa data"` (tipo do contrato em conflito) |
| Contrato em aberto a encerrar tem rendas depois do encerramento | **409** `"O contrato {tipo} em aberto possui rendas depois de {data} e não pode ser encerrado"` |
| Período cruza contrato excluído com dados, sem `deletedDataAction` | **409** com `code = "DELETED_CONTRACT_DATA"` (formato abaixo) |
| `REUSE` com contrato excluído de outro tipo | **400** `"Só é possível reaproveitar os dados de um contrato excluído do mesmo tipo (PJ)"` |
| `deletedDataAction` com valor inválido | **400** |

**Formato do aviso (RN-CTR-10):**
```json
{
  "message": "Existem dados de contratos excluídos neste período. Informe deletedDataAction=REUSE para reaproveitar as rendas e custos ou deletedDataAction=DISCARD para apagá-los",
  "status": 409,
  "timestamp": 1731600000000,
  "code": "DELETED_CONTRACT_DATA",
  "deletedContracts": [
    { "id": 7, "contractType": "PJ", "initDate": "2026-01-01", "endDate": null, "incomes": 3, "costs": 5 }
  ],
  "options": ["REUSE", "DISCARD"]
}
```

**Exemplo (REUSE):** contrato PJ de R$ 50/h excluído com renda de jan/2026 (20 dias → R$ 8.000) e custo de 10% (R$ 800). Criando um PJ de R$ 52/h no mesmo período com `?deletedDataAction=REUSE`, a renda passa a R$ 8.320, o custo a R$ 832 e o saldo do mês a R$ 7.488.

### RF-06 — Criar contrato CLT · `POST /api/v2/contracts/employment/clt`

**Entrada:** `netSalary` (obrigatório, > 0), `grossSalary` (obrigatório, > 0), `contractInitDate` (obrigatório), `contractEndDate` (opcional), `?deletedDataAction` (opcional).

**Fluxo e erros:** idênticos ao RF-05.

### RF-06A — Editar contrato · `PUT /api/v2/contracts/employment/pj/{id}` e `PUT /api/v2/contracts/employment/clt/{id}`

**Entrada:** o mesmo corpo da criação do respectivo tipo (todos os campos, edição completa) e `?deletedDataAction` opcional.

**Fluxo principal (transacional)**
1. Valida o corpo; busca o contrato ativo do usuário e confere o tipo do endpoint.
2. Valida as datas, trava o usuário e confere que o novo período contém todas as rendas do contrato (RN-CTR-12).
3. Confere sobreposição com os **outros** contratos ativos.
4. Procura contratos excluídos com dados no novo período (RN-CTR-10).
5. Aplica as novas datas e valores.
6. Recalcula as rendas automáticas do contrato e os custos percentuais dos meses afetados (RN-CTR-11).
7. Aplica `DISCARD`/`REUSE` aos dados de contratos excluídos, se houver.
8. **200** com o contrato atualizado.

| Condição | Resultado |
|---|---|
| Corpo inválido | **400** |
| Contrato inexistente, de outro usuário ou excluído | **404** `"Contrato não encontrado"` |
| Endpoint de tipo diferente do contrato | **400** `"O contrato informado não é do tipo {PJ\|CLT}"` |
| Data final anterior à inicial | **400** |
| Rendas do contrato ficariam fora do novo período | **400** `"Existem rendas deste contrato fora do novo período"` |
| Sobrepõe outro contrato ativo | **409** `"Já existe um contrato {CLT\|PJ} ativo para essa data"` |
| Cruza contrato excluído com dados, sem `deletedDataAction` | **409** `DELETED_CONTRACT_DATA` |

### RF-06B — Excluir contrato · `DELETE /api/v2/contracts/{id}`

**Fluxo principal (transacional)**
1. Trava o usuário; busca o contrato ativo do usuário.
2. Identifica as rendas do contrato e os custos a arquivar (RN-CTR-09).
3. Sem rendas e sem custos → apaga o contrato de vez. Senão → marca `deleted_at` e arquiva os custos.
4. Recalcula os custos percentuais dos meses das rendas do contrato (afeta meses de fronteira cobertos também por outro contrato).
5. **204 No Content**.

| Condição | Resultado |
|---|---|
| Contrato inexistente, de outro usuário ou já excluído | **404** `"Contrato não encontrado"` |

---

## 7. Rendas, balanço mensal e custos

### Regras gerais de renda
- **RN-REN-01** — Toda renda pertence ao contrato **ativo na data de referência** (RN-CTR-02).
- **RN-REN-02** — O tipo informado (`contractType`) deve ser igual ao tipo do contrato ativo.
- **RN-REN-03** — **Valor da renda**:
  - Se `amount` informado **e > 0** → usa o valor informado (manual).
  - Senão → cálculo automático:
    - **CLT:** valor = `netSalary` (salário líquido) do contrato.
    - **PJ:** valor = `8 horas × businessDays × hourlyRate`.
- **RN-REN-04** — **Dias úteis PJ automáticos:** se `businessDays` não for informado (nulo ou ≤ 0), o backend usa os dias úteis do **mês anterior** à `referenceDate` no calendário da cidade de São Paulo (dias de semana menos feriados nacionais, o estadual de 9/7 e os municipais; pontos facultativos como Carnaval não contam). Ex.: renda de 12/12/2026 → novembro/2026 = 19 dias. Quando informado (1–31), o valor do usuário prevalece. Isso acontece antes do cálculo do valor. Consulta: `GET /api/v2/business-days/pj-income-suggestion?referenceDate=` e `GET /api/v2/business-days/{year}/{month}`.
- **RN-REN-05** — **PJ: uma renda por mês.** Ao criar renda PJ é criado um registro de horas (`PjMonthlyWork`) para o mês/ano; se já existir registro de horas do usuário nesse mês/ano, a criação é bloqueada.
- **RN-REN-06** — O registro de horas é vinculado ao **mesmo contrato PJ ativo na data da renda** (o contrato pode ter começado no meio do mês).
- **RN-REN-07** — **CLT: sem limite** de rendas por mês; `businessDays` é ignorado.
- **RN-REN-08** — A primeira renda de um mês **cria o balanço mensal** (ano/mês) do usuário, se não existir.
- **RN-REN-09** — Excluir renda PJ exclui também o registro de horas do mesmo contrato e mês. O balanço mensal e os custos do mês **não** são excluídos.
- **RN-REN-10** — **Ao criar, editar ou excluir uma renda, todos os custos PERCENTAGE do mês são recalculados** sobre a nova renda total do mês (sem renda → valor 0). O resumo (renda, despesa, saldo) é sempre calculado na hora, então reflete o novo valor.
- **RN-REN-11** — Cada renda guarda se o valor foi **manual** (`amount > 0` informado) ou **automático**. Rendas antigas, sem essa marcação, são consideradas automáticas quando o valor gravado bate com o cálculo pelo contrato.
- **RN-REN-12** — **Recálculo por mudança de contrato:** quando o contrato muda de valor (edição) ou quando rendas são reaproveitadas de um contrato excluído (REUSE), as rendas **automáticas** são recalculadas com os valores do contrato atual (CLT: salário líquido; PJ: 8 × dias úteis × valor/hora). Rendas **manuais** mantêm o valor. Depois, os custos percentuais dos meses afetados são recalculados (RN-REN-10).
- **RN-REN-13** — Rendas de contratos excluídos não aparecem em nenhum GET e não podem ser editadas nem excluídas (404) até o contrato ser resolvido (RN-CTR-10).

### RF-07 — Criar renda · `POST /api/v2/incomes`

**Entrada:**
| Campo | Regra |
|---|---|
| `description` | obrigatório, não vazio |
| `referenceDate` | obrigatório (yyyy-MM-dd) |
| `contractType` | obrigatório, `CLT` ou `PJ` |
| `amount` | opcional, ≥ 0 (0 ou nulo = cálculo automático) |
| `businessDays` | opcional; para PJ, se ausente usa os dias úteis do mês anterior (RN-REN-04); quando informado, entre 1 e 31 |

**Fluxo principal (transacional)**
1. Valida o corpo (RN-VAL-01).
2. Busca o contrato ativo na `referenceDate` (RN-REN-01).
3. Confere o tipo (RN-REN-02).
4. PJ: preenche os dias úteis se ausentes (RN-REN-04).
5. Obtém ou cria o balanço mensal (RN-REN-08).
6. Resolve o valor (RN-REN-03).
7. **Se PJ:** verifica se já há horas no mês (RN-REN-05) e cria o registro de horas no contrato ativo (RN-REN-06).
8. Salva a renda ligada ao contrato, ao balanço e ao usuário.
9. Recalcula os custos percentuais do mês (RN-REN-10).
10. **201 Created** sem corpo.

**Erros** (na ordem em que são avaliados)
| # | Condição | Resultado |
|---|---|---|
| 1 | Corpo inválido | **400** com os campos |
| 2 | Nenhum contrato ativo na data | **404** `"Contrato ativo não encontrado"` |
| 3 | Tipo informado ≠ tipo do contrato ativo | **400** `"O contrato ativo para essa data é CLT"` (ou `PJ`) |
| 4 | PJ e já existem horas no mês/ano | **409** `"Já existe horas cadastradas para esse mês e ano"` |

Qualquer erro desfaz tudo (inclusive o balanço mensal recém-criado).

**Exemplos de valor**
| Contrato | Entrada | Valor gravado |
|---|---|---|
| CLT, líquido 5.000 | sem `amount` | 5.000,00 |
| CLT, líquido 5.000 | `amount` = 5.500 | 5.500,00 |
| CLT | `amount` = 0 | 5.000,00 (0 não conta como manual) |
| PJ, 100/h | `businessDays` = 21, sem `amount` | 8 × 21 × 100 = 16.800,00 |
| PJ, 100/h | `businessDays` = 21, `amount` = 15.000 | 15.000,00 |
| PJ, 100/h, contrato desde 15/03 | renda 20/03, `businessDays` = 10 | 8.000,00 |

### RF-08 — Listar rendas · `GET /api/v2/incomes?page=&size=`

**Fluxo:** **200** com página de `{ id, amount, description, referenceDate, contractType, businessDays }` das rendas do usuário (CLT e PJ) de contratos **não excluídos**, ordenada por `referenceDate` decrescente. `businessDays` vem preenchido para PJ e nulo para CLT.

| Condição | Resultado |
|---|---|
| `page`/`size` ausente | **400** |

### RF-08A — Buscar renda · `GET /api/v2/incomes/{id}`

| Condição | Resultado |
|---|---|
| Renda do usuário, de contrato não excluído | **200** `{ id, amount, description, referenceDate, contractType, businessDays }` |
| Inexistente, de outro usuário ou de contrato excluído | **404** `"Renda não encontrada"` |

### RF-08B — Editar renda · `PUT /api/v2/incomes/{id}`

**Entrada:**
| Campo | Regra |
|---|---|
| `description` | obrigatório, não vazio |
| `referenceDate` | obrigatório; deve ficar **no mesmo mês** e dentro do período do contrato da renda |
| `amount` | opcional, ≥ 0 (> 0 = manual; 0 ou nulo = automático pelo contrato) |
| `businessDays` | opcional (1–31); para PJ, se ausente usa os dias úteis do mês anterior (RN-REN-04); ignorado para CLT |

**Fluxo principal (transacional)**
1. Valida o corpo; busca a renda visível do usuário.
2. Confere mês e período do contrato.
3. PJ: atualiza os dias úteis do registro de horas do mês.
4. Define o valor: manual (`amount > 0`) ou automático (RN-REN-03) e grava a marcação (RN-REN-11).
5. Recalcula os custos percentuais do mês (RN-REN-10).
6. **200** com a renda atualizada.

| Condição | Resultado |
|---|---|
| Corpo inválido | **400** |
| Renda inexistente, de outro usuário ou de contrato excluído | **404** `"Renda não encontrada"` |
| Data em outro mês | **400** `"Para mudar o mês da renda, exclua-a e crie uma nova"` |
| Data fora do período do contrato | **400** `"A data informada está fora do período do contrato da renda"` |

**Exemplo:** renda PJ de 20 dias a R$ 50/h (R$ 8.000) com custo de 10% (R$ 800). Editando para `amount = 9000` → custo R$ 900 e saldo R$ 8.100. Editando depois para `amount = 0` e 21 dias → renda volta a ser automática: R$ 8.400, custo R$ 840.

### RF-09 — Excluir renda · `DELETE /api/v2/incomes/{id}` (ou `DELETE /api/v2/incomes?id=`)

**Fluxo principal (transacional)**
1. Busca a renda pelo id e usuário.
2. Exclui o registro de horas PJ do mesmo contrato e mês, se houver (RN-REN-09).
3. Exclui a renda.
4. Recalcula os custos percentuais do mês (RN-REN-10).
5. **204 No Content**.

| Condição | Resultado |
|---|---|
| Renda inexistente, de outro usuário ou de contrato excluído | **404** `"Renda não encontrada"` |

> Se a última renda de um mês for excluída, os custos daquele mês continuam existindo (percentuais com valor 0), mas criar/editar custos e consultar o resumo desse mês passam a retornar 404 até uma nova renda ser lançada (RN-CST-02). Excluir os custos continua possível (RF-15).

---

### Balanço mensal

### RF-10 — Períodos disponíveis · `GET /api/v2/monthly-balance/available-periods`

**Fluxo:** **200** com os balanços mensais do usuário que possuem **ao menos uma renda**, agrupados por ano:
```json
[ { "availableYear": 2026, "availableMonth": [ { "value": 3, "name": "Março" } ] } ]
```
- **RN-BAL-01** — Balanço sem renda vinculada (ex.: todas as rendas excluídas) não aparece.
- **RN-BAL-02** — Nomes dos meses em português (Janeiro … Dezembro).
- A ordenação de anos/meses não é garantida.

---

### Resumo financeiro

### RF-11 — Resumo do mês · `GET /api/v2/financial-balance/month?year=&month=`

**Fluxo principal**
1. Lista todos os custos do mês (ordenados por valor decrescente).
2. **Renda** = soma das rendas cuja `referenceDate` está no ano/mês.
3. **Despesa** = soma dos valores de **todos** os custos do mês (pagos e não pagos).
4. **Saldo** = renda − despesa (pode ser negativo).
5. **200** `{ moneySummary: { income, expense, balance }, costs: [...] }`.

| Condição | Resultado |
|---|---|
| Nenhuma renda no mês | **404** `"Cadastre uma renda em {mm}/{aaaa} antes de lançar gastos nesse mês"` |
| `year`/`month` ausente | **400** |

- **RN-RES-01** — O status `paid` não altera o cálculo de despesa.

---

### Custos

### Regras gerais de custo
- **RN-CST-01** — Custo pertence a um **balanço mensal existente**; o balanço não é criado pelo custo.
- **RN-CST-02** — **Regra de negócio: só se cadastra (ou edita) custo em mês que tem renda.** Criação, edição, importação e prévia exigem renda no mês (de destino) — inclusive para custos **FIXOS**. Sem renda → **404**.
- **RN-CST-03** — **Tipos de cálculo:**
  - **FIXED:** valor = `amount` informado.
  - **PERCENTAGE:** valor = `renda total do mês × percentage ÷ 100`, arredondado só no final (RN-MON-01). Ex.: renda 10.000 e 12,5% → 1.250,00.
- **RN-CST-04** — `percentage` é sempre obrigatório e fica entre 0 e 100 (para FIXED, envie 0).
- **RN-CST-05** — Custo **percentual acompanha a renda**: é recalculado quando uma renda do mês é criada ou excluída (RN-REN-10) e quando o próprio custo é editado.
- **RN-CST-06** — Custo **recorrente** (`recurrent = true`) é o que pode ser importado para outro mês.
- **RN-CST-07** — O mês de um custo não pode ser alterado (a edição usa sempre o mês original).
- **RN-CST-08** — Criação, edição e exclusão retornam o custo + `moneySummary` recalculado do mês. Nesse retorno, mês sem renda é tratado como renda 0.
- **RN-CST-09** — Custos **arquivados** pela exclusão de um contrato (RN-CTR-09) não aparecem em listagens, resumo, prévia/importação de recorrentes, e não podem ser editados nem excluídos (404) até o contrato ser resolvido com `REUSE` (voltam) ou `DISCARD` (são apagados).

### RF-12 — Listar custos do mês · `GET /api/v2/cost?year=&month=`

**Fluxo:** **200** com lista `{ id, calculationType, amount, percentage, description, recurrent, paid }` ordenada por `amount` decrescente. Mês sem custos → lista vazia. Não exige renda.

### RF-13 — Criar custo · `POST /api/v2/cost`

**Entrada:**
| Campo | Regra |
|---|---|
| `referenceMonth` | obrigatório, 1–12 |
| `referenceYear` | obrigatório |
| `description` | obrigatório, não vazio |
| `recurrent`, `paid` | obrigatórios |
| `calculationType` | obrigatório, `FIXED` ou `PERCENTAGE` |
| `percentage` | obrigatório, 0–100 |
| `amount` | obrigatório, ≥ 0 (ignorado em PERCENTAGE) |

**Fluxo principal (transacional)**
1. Valida o corpo (RN-VAL-01).
2. Busca o balanço mensal do ano/mês (RN-CST-01).
3. Busca a renda total do mês (RN-CST-02).
4. Calcula o valor conforme o tipo (RN-CST-03).
5. Salva o custo e recalcula o resumo do mês (já incluindo o novo custo).
6. **201** `{ id, calculationType, amount, description, recurrent, paid, percentage, moneySummary }`.

| Condição | Resultado |
|---|---|
| Corpo inválido | **400** com os campos |
| Não existe balanço mensal no ano/mês | **404** `"Não foi encontrado o mês {m} e ano {a}"` |
| Balanço existe mas sem renda | **404** `"Cadastre uma renda em {mm}/{aaaa} antes de lançar gastos nesse mês"` |

### RF-14 — Editar custo · `PUT /api/v2/cost?id=`

**Entrada:** `description`, `calculationType`, `amount` (≥ 0), `percentage` (0–100), `recurrent`, `paid` — todos obrigatórios.

**Fluxo principal (transacional)**
1. Valida o corpo; busca o custo pelo id e usuário.
2. Recalcula o valor usando o **mês original** do custo e a renda atual desse mês (RN-CST-03, RN-CST-07).
3. Atualiza valor, percentual, descrição, pago, recorrente e tipo.
4. **200** com custo + `moneySummary` do mês.

| Condição | Resultado |
|---|---|
| Corpo inválido | **400** |
| Custo inexistente ou de outro usuário | **404** `"Custo não encontrado"` |

### RF-15 — Excluir custo · `DELETE /api/v2/cost?id=`

**Fluxo principal (transacional)**
1. Busca o custo pelo id e usuário.
2. Exclui.
3. Recalcula o resumo do mês (renda ausente = 0).
4. **200** com os dados do custo excluído + `moneySummary` atualizado.

| Condição | Resultado |
|---|---|
| Custo inexistente ou de outro usuário | **404** `"Custo não encontrado"` |

> A exclusão funciona mesmo que todas as rendas do mês já tenham sido excluídas.

### RF-16 — Prévia de importação de recorrentes · `GET /api/v2/cost/recurrent/origin-destination?sourceReferenceYear=&sourceReferenceMonth=&targetReferenceYear=&targetReferenceMonth=`

**Fluxo principal**
1. Busca o balanço mensal do **destino**.
2. Confere que origem e destino são meses diferentes (RN-IMP-01).
3. Busca os custos **recorrentes** da **origem** e a renda total do **destino**.
4. Descarta os que já existem no destino (RN-IMP-02).
5. Monta as cópias recalculadas: FIXED mantém o valor; PERCENTAGE = renda do destino × percentual ÷ 100.
6. **200** com `[{ id: null, calculationType, amount, percentage, description }]`. **Nada é gravado.**

| Condição | Resultado |
|---|---|
| Algum dos 4 parâmetros ausente | **400** |
| Destino sem balanço mensal | **404** `"Não foi encontrado o mês {m} e ano {a}"` |
| Origem = destino | **400** `"O mês de origem e o mês de destino devem ser diferentes"` |
| Destino sem renda | **404** `"Cadastre uma renda em {mm}/{aaaa}…"` |
| Origem sem recorrentes, ou todos já existem no destino | **200** lista vazia |

### RF-17 — Importar custos recorrentes · `POST /api/v2/cost/import-recurrent`

**Entrada:** `sourceReferenceYear`, `sourceReferenceMonth` (1–12), `targetReferenceYear`, `targetReferenceMonth` (1–12) — todos obrigatórios.

**Fluxo principal (transacional):** mesmo cálculo do RF-16, gravando as cópias no balanço do destino com descrição, tipo, percentual e `recurrent = true` da origem e **`paid = false`** (RN-IMP-03). **201** sem corpo.

| Condição | Resultado |
|---|---|
| Corpo inválido | **400** |
| Destino sem balanço mensal | **404** |
| Origem = destino | **400** `"O mês de origem e o mês de destino devem ser diferentes"` |
| Destino sem renda | **404** |
| Nada a importar | **201** e nada é criado |

- **RN-IMP-01** — Origem e destino precisam ser meses diferentes.
- **RN-IMP-02** — **Sem duplicidade:** um custo da origem é pulado se o destino já tiver um custo com a mesma descrição (ignorando maiúsculas e espaços nas pontas) e o mesmo tipo de cálculo. Importar duas vezes não duplica.
- **RN-IMP-03** — Custos importados chegam **não pagos**.

---

## 8. Cartão de crédito

### Regras de normalização de descrição
- **RN-NRM-01** — Cada usuário tem uma lista **ordenada** de mapeamentos (posição 1..N, contígua, única por usuário).
- **RN-NRM-02** — Tipos de mapeamento:
  - **CLASSIFY:** a linha recebe a categoria `value`.
  - **IGNORE:** a linha é gravada sem categoria e fica fora de todos os relatórios.
- **RN-NRM-03** — **Preparação da descrição antes do match:** remove acentos, apara espaços, troca espaço não separável por espaço comum e remove o sufixo `- parcela …` (ex.: `"Loja X - Parcela 2/10"` → `"Loja X"`).
- **RN-NRM-04** — **Match:** a regex é compilada sem acentos, com `CASE_INSENSITIVE | UNICODE_CASE`, e testada com `find()` (basta encontrar em qualquer parte). Vale a **primeira regra pela posição** que casar.
- **RN-NRM-05** — **Sem match** → categoria `"Outros"`. Descrição nula → `"Outros"`.
- **RN-NRM-06** — **Parcelado:** a despesa é marcada `installment = true` se a descrição original contém "parcela" (sem diferenciar maiúsculas).
- **RN-NRM-07** — Alterar mapeamentos **não** altera despesas já gravadas; é preciso reenviar a fatura ou chamar o reprocessamento (RF-33).

### Regras de mapeamento (CRUD)
- **RN-MAP-01** — `type` nulo → `CLASSIFY`.
- **RN-MAP-02** — `pattern` obrigatório, não vazio, até **500** caracteres e regex válida.
- **RN-MAP-03** — Para `CLASSIFY`, `value` obrigatório, não vazio, **aparado**, até **255** caracteres. Para `IGNORE`, `value` é sempre gravado como nulo (o enviado é descartado).
- **RN-MAP-04** — Posições são sempre renumeradas 1..N sem buracos após criar, mover, excluir ou reordenar (gravação em duas fases com posições negativas para não violar a unicidade).
- **RN-MAP-05** — Operações de escrita travam (lock pessimista) os mapeamentos do usuário, evitando corrida entre requisições simultâneas.

### RF-18 — Listar mapeamentos · `GET /api/v2/description-mappings`
**200** com `[{ id, position, pattern, type, value }]` ordenado por posição.

### RF-19 — Buscar mapeamento · `GET /api/v2/description-mappings/{id}`
| Condição | Resultado |
|---|---|
| Encontrado entre os do usuário | **200** objeto |
| Inexistente / de outro usuário | **404** `"Mapeamento não encontrado"` |

### RF-20 — Criar mapeamento · `POST /api/v2/description-mappings`

**Entrada:** `pattern`, `value`, `type`, `position` (opcional).

**Fluxo principal (transacional)**
1. Resolve tipo (RN-MAP-01); valida pattern (RN-MAP-02) e value (RN-MAP-03).
2. Trava e carrega os mapeamentos do usuário (N itens).
3. Posição: nula → N+1 (fim da lista); informada → deve estar entre 1 e N+1.
4. Insere na posição; os seguintes descem uma posição; renumera.
5. **201** com o mapeamento criado.

| Condição | Resultado |
|---|---|
| Pattern nulo/vazio | **400** `"A regex é obrigatória"` |
| Pattern > 500 caracteres | **400** `"A regex deve ter no máximo 500 caracteres"` |
| Regex inválida | **400** `"Regex inválida: <detalhe>"` |
| CLASSIFY sem value | **400** `"O valor normalizado é obrigatório para mapeamentos do tipo CLASSIFY"` |
| Value > 255 caracteres | **400** `"O valor deve ter no máximo 255 caracteres"` |
| Posição fora de 1..N+1 | **400** `"Posição deve estar entre 1 e {N+1}"` |

### RF-21 — Editar mapeamento · `PUT /api/v2/description-mappings/{id}`

**Fluxo principal (transacional)**
1. Trava e carrega os mapeamentos; localiza o id.
2. Revalida e atualiza pattern, type e value (mesmas regras do RF-20).
3. Se `position` informada **e** diferente da atual: deve estar entre 1 e N; move o item e renumera. Caso contrário, apenas salva.
4. **200** com o mapeamento.

| Condição | Resultado |
|---|---|
| Id não pertence ao usuário | **404** `"Mapeamento não encontrado"` |
| Validações de pattern/value | **400** (iguais ao RF-20) |
| Nova posição fora de 1..N | **400** `"Posição deve estar entre 1 e {N}"` |

> A edição é completa: `pattern` é sempre obrigatório, mesmo que só se queira mudar a posição.

### RF-22 — Excluir mapeamento · `DELETE /api/v2/description-mappings/{id}`
Remove e renumera os demais. **204**. Id não pertence ao usuário → **404** `"Mapeamento não encontrado"`.

### RF-23 — Reordenar · `PUT /api/v2/description-mappings/order`

**Entrada:** `{ "ids": [3, 1, 2, …] }` — a nova ordem completa.

| Condição | Resultado |
|---|---|
| Corpo ou `ids` nulo | **400** `"Informe a lista completa de ids na nova ordem"` |
| Id nulo ou repetido | **400** `"A lista de ids não pode ter valores nulos ou repetidos"` |
| Conjunto diferente dos ids do usuário (faltando, sobrando, de outro usuário) | **400** `"A lista deve conter exatamente todos os mapeamentos do usuário ({N} ids)"` |
| Válido | Posição = índice na lista + 1; **200** com a lista reordenada |

### RF-24 — Carregar mapeamentos padrão · `POST /api/v2/description-mappings/defaults`

| Condição | Resultado |
|---|---|
| Usuário já tem algum mapeamento | **409** `"O usuário já possui mapeamentos cadastrados"` |
| Usuário sem mapeamentos | Cria **39 regras** na ordem padrão; **201** com a lista |

Regras padrão (na ordem):
1. **IGNORE** — "pagamento(s) recebido", "estorno" (2 regras).
2. **Assinaturas** (14) — Amazon Prime, Prime aluguel, Amazon Ad Free, Google/YouTube/One/Play, HBO Max, Microsoft subscription, Match Fit, iFood Club, Meli+, Vivo, Ebanx/Xsolla, Crunchyroll, Google Chess.
3. **Transporte** (5) — Uber, 99app, 99 Ride, UberRides.
4. **Delivery** (4) — iFood (`IFD*`), 99food.
5. **Amazon** (1), **Steam** (1).
6. **Mercado Livre** (3) — mercadolivre, mercadopago, prefixo `MP`.
7. **Alimentação** (1) — padaria.
8. **Compras Online** (7) — Shopee, Magalu, Kabum, Nike, Centauro, Ferreira Costa, Nuuvem.
9. **Saúde** (1) — farmácias / Pague Menos / Raia Drogasil / pharma.

> Como a ordem importa (RN-NRM-04), "Amazon Prime" vira **Assinaturas** porque vem antes da regra genérica "amazon".

### RF-25 — Prévia de normalização · `GET /api/v2/description-mappings/preview?description=`

**Fluxo:** aplica as regras atuais do usuário à descrição e retorna **200**:
```json
{ "rawDescription": "...", "normalizedDescription": "Delivery" | "Outros" | null,
  "ignored": false, "matchedMappingId": 7, "matchedPosition": 20 }
```
| Caso | normalizedDescription | ignored | matchedMappingId/Position |
|---|---|---|---|
| Casou CLASSIFY | categoria | false | id / posição |
| Casou IGNORE | null | true | id / posição |
| Nenhuma regra casou | "Outros" | false | null / null |

Nada é gravado. `description` ausente → **400**.

---

### Faturas

### RF-26 — Upload de fatura · `POST /api/v2/file/invoices` (multipart/form-data)

**Entrada:** `file` (CSV), `invoiceReferenceYear`, `invoiceReferenceMonth`.

**Formato do CSV**
- Primeira linha é cabeçalho (ignorada).
- Coluna 1: data no formato `yyyy-MM-dd`; coluna 2: descrição; coluna 3: valor.
- Valor aceita `1.234,56` (BR), `1,234.56` (US), `12.5`, com aspas e espaços removidos.

**Fluxo principal (transacional)**
1. Valida mês e ano (RN-FAT-01).
2. Escolhe o leitor do arquivo (RN-FAT-06).
3. Trava a linha do usuário no banco até o fim da transação (RN-FAT-04).
4. Lê as linhas.
5. Normaliza cada descrição (RN-NRM-03 a 06) com as regras do usuário; as **IGNORE** são gravadas sem categoria.
6. Apaga **todas** as despesas do usuário naquele ano/mês de fatura.
7. Grava as novas despesas. **204 No Content**.

| Condição | Resultado |
|---|---|
| Mês < 1 ou > 12 | **400** `"O mês {m} é inválido"` |
| Ano > ano seguinte ao corrente ou < 2000 | **400** `"O ano {a} é inválido"` |
| Arquivo que não é CSV | **400** `"Formato de arquivo não suportado. Envie um arquivo CSV"` |
| CSV ilegível, data ou valor inválido, coluna faltando | **400** `"Erro ao ler arquivo"` |
| Parâmetro ausente | **400** |

- **RN-FAT-01** — Mês 1–12; ano entre 2000 e o ano seguinte ao atual (a fatura de janeiro pode ser enviada em dezembro).
- **RN-FAT-02** — **Reenvio substitui**: subir de novo a fatura de um mesmo mês apaga a anterior (operação idempotente por mês).
- **RN-FAT-03** — Valores negativos (créditos) são gravados como estão; os que casam com uma regra IGNORE ficam fora dos relatórios.
- **RN-FAT-04** — Uploads simultâneos do **mesmo usuário** são serializados por uma trava no banco (vale entre várias instâncias e é liberada só no commit). Usuários diferentes não se bloqueiam.
- **RN-FAT-05** — O período da fatura é o informado na requisição, independente das datas das linhas.
- **RN-FAT-06** — O arquivo é aceito como CSV se o *Content-Type* for `text/csv` **ou** se o nome terminar em `.csv` (alguns navegadores enviam CSV como `application/vnd.ms-excel`).

### RF-27 — Despesas agrupadas da fatura · `GET /api/v2/credit-card-expenses?invoiceYear=&invoiceMonth=`

**Fluxo:** **200** com
```json
[ { "normalizedDescription": "Delivery", "totalAmount": 350.20,
    "expensesDetails": [ { "rawDescription": "...", "expenseDate": "2026-03-02", "amount": 120.00 } ] } ]
```
- Ignora despesas com categoria nula.
- Grupos ordenados por `totalAmount` decrescente; detalhes por `amount` decrescente.
- Mês sem fatura → lista vazia.

### RF-28 — Meses com fatura · `GET /api/v2/credit-card-expenses/available-months`

**200** com `[{ availableYear, availableMonth: [{ value, name }] }]` — anos **decrescentes**, meses **crescentes**, nomes em português.

### RF-29 — Total da fatura por mês (gráfico) · `GET /api/v2/credit-card-expenses/graph/total-amount-by-month`

**Parâmetros opcionais:** `invoiceStartYear`, `invoiceStartMonth`, `invoiceEndYear`, `invoiceEndMonth`.

- **RN-GRF-01** — Padrões: início = mês atual − 12 meses (janela de **13 meses**); fim = mês atual. Cada parâmetro ausente é preenchido individualmente com o padrão.
- Soma por ano/mês das despesas com categoria (ignoradas ficam de fora), ordenada cronologicamente.
- **200** `[{ invoiceMonth, invoiceYear, total }]`; meses sem dados não aparecem.

| Condição | Resultado |
|---|---|
| Mês informado fora de 1–12 | **400** `"O mês {m} é inválido"` |
| Início depois do fim | **400** `"O período inicial deve ser anterior ou igual ao período final"` |

### RF-30 — Evolução das 8 maiores categorias · `GET /api/v2/credit-card-expenses/graph/top-expenses-evolution`

1. Janela fixa: mês atual − 11 até mês atual (**12 meses**).
2. Seleciona as **8 categorias** com maior soma na janela.
3. Retorna a soma mensal de cada uma dessas categorias na janela, em ordem cronológica.
4. **200** `[{ category, year, month, total }]`.

### RF-31 — Percentual por categoria · `GET /api/v2/credit-card-expenses/percentage?month=&year=`

- Percentual de cada categoria = soma da categoria × 100 ÷ soma total do mês (apenas despesas com categoria).
- Ordenado do maior para o menor; sem arredondamento aplicado pela aplicação.
- **200** `[{ month, year, normalizedDescription, percentage }]`; sem dados → lista vazia.

### RF-32 — Percentual parcelado × à vista · `GET /api/v2/credit-card-expenses/installment-percentage?month=&year=`

- `installmentPercentage` = soma das parceladas × 100 ÷ total; `nonInstallmentPercentage` = soma das à vista × 100 ÷ total (apenas com categoria).
- **200** `{ month, year, installmentPercentage, nonInstallmentPercentage }`.
- Sem dados no mês → **200** com corpo vazio.

### RF-33 — Reprocessar descrições · `PUT /api/v2/credit-card-expenses/reprocessing-descriptions`

1. Carrega **todas** as despesas do usuário (todos os meses).
2. Reaplica as regras atuais: recalcula categoria e flag de parcelado.
3. Grava. **200** sem corpo.

- **RN-REP-01** — Despesas que passarem a casar com IGNORE **não são apagadas**; ficam com categoria nula e passam a ser excluídas de todos os relatórios.
- **RN-REP-02** — Despesas ignoradas voltam a aparecer no reprocessamento se a regra IGNORE mudar. Só não voltam as de faturas enviadas antes desta regra existir (é preciso reenviar a fatura).

---

## 9. Histórico de correções

Pontos de atenção levantados na primeira versão deste documento e como ficaram:

| # | Ponto | Situação |
|---|---|---|
| 1 | Validações dos DTOs não rodavam (`@Valid` e `spring-boot-starter-validation` ausentes) | **Corrigido** — corpos validados, 400 com os campos (RN-VAL-01) |
| 2 | Login com credencial inválida → 500 | **Corrigido** — 401 `"E-mail ou senha inválidos"` |
| 3 | Username duplicado → 500 | **Corrigido** — 409 `"Username já cadastrado"` |
| 4 | `/auth/me` público e 500 sem token | **Corrigido** — rota autenticada, 401 sem token |
| 5 | Sobreposição só contra PJ e sem detectar "envolvimento" | **Corrigido** — RN-CTR-06 contra todos os contratos, períodos completos |
| 6 | Criação de contrato não atômica | **Corrigido** — RN-CTR-07 |
| 7 | PJ sem `amount` e `businessDays` → 500 | **Corrigido** — 400 de dias úteis antes do cálculo |
| 8 | PJ iniciado após o dia 1 não aceitava renda | **Corrigido** — RN-REN-06 |
| 9 | Listagem de rendas mostrava só PJ | **Corrigido** — RF-08 lista CLT e PJ |
| 10 | Custo FIXO também exige renda no mês | **Mantido — regra de negócio** (RN-CST-02) |
| 11 | Excluir custo de mês sem renda era desfeito | **Corrigido** — RF-15 |
| 12 | Fator percentual arredondado a 2 casas (12,5% → 12%) | **Corrigido** — RN-MON-01 |
| 13 | Importação duplicava e copiava `paid` | **Corrigido** — RN-IMP-01 a 03 |
| 14 | Upload não-CSV → 500 | **Corrigido** — 400 e aceita `.csv` com outro Content-Type (RN-FAT-06) |
| 15 | Trava de upload global, em memória e liberada antes do commit | **Corrigido** — RN-FAT-04 |
| 16 | Mês inválido no gráfico → 500 | **Corrigido** — 400 (RF-29) |
| 17 | Custo percentual não acompanhava a renda | **Corrigido** — RN-REN-10 / RN-CST-05 |

O CRUD de contratos e rendas, a exclusão lógica e o recálculo são cobertos por `src/test/java/pedro/cost/control/e2e/ContractIncomeCrudE2ETest.java`.

---

## 10. Matriz endpoint × erros

| Método | Rota | Sucesso | Erros de negócio |
|---|---|---|---|
| POST | `/api/v2/auth/register` | 201 | 400 corpo inválido · 409 e-mail duplicado · 409 username duplicado |
| POST | `/api/v2/auth/login` | 200 token | 400 corpo inválido · 401 credencial inválida |
| GET | `/api/v2/auth/me` | 200 | 401 sem token |
| GET | `/api/v2/contracts` | 200 página (não excluídos) | 400 sem page/size |
| GET | `/api/v2/contracts/{id}` | 200 | 404 |
| POST | `/api/v2/contracts/employment/pj` | 201 | 400 corpo/datas inválidos · 409 sobreposição · 409 rendas após encerramento · 409 `DELETED_CONTRACT_DATA` · 400 REUSE de outro tipo |
| POST | `/api/v2/contracts/employment/clt` | 201 | idem PJ |
| PUT | `/api/v2/contracts/employment/pj/{id}` | 200 contrato | 400 corpo/datas · 404 · 400 tipo errado · 400 rendas fora do período · 409 sobreposição · 409 `DELETED_CONTRACT_DATA` |
| PUT | `/api/v2/contracts/employment/clt/{id}` | 200 contrato | idem PJ |
| DELETE | `/api/v2/contracts/{id}` | 204 (exclusão lógica) | 404 |
| POST | `/api/v2/incomes` | 201 | 400 corpo inválido · 404 sem contrato ativo · 400 tipo divergente · 400 PJ sem dias úteis · 409 horas já lançadas no mês |
| GET | `/api/v2/incomes` | 200 página (CLT e PJ, contratos não excluídos) | 400 sem page/size |
| GET | `/api/v2/incomes/{id}` | 200 | 404 |
| PUT | `/api/v2/incomes/{id}` | 200 renda | 400 corpo · 404 · 400 outro mês · 400 fora do contrato · 400 PJ sem dias úteis |
| DELETE | `/api/v2/incomes/{id}` ou `?id=` | 204 | 404 renda não encontrada |
| GET | `/api/v2/monthly-balance/available-periods` | 200 | — |
| GET | `/api/v2/financial-balance/month` | 200 | 404 sem renda no mês |
| GET | `/api/v2/cost` | 200 | — |
| POST | `/api/v2/cost` | 201 + resumo | 400 corpo inválido · 404 mês não encontrado · 404 sem renda |
| PUT | `/api/v2/cost?id=` | 200 + resumo | 400 corpo inválido · 404 custo · 404 sem renda |
| DELETE | `/api/v2/cost?id=` | 200 + resumo | 404 custo |
| GET | `/api/v2/cost/recurrent/origin-destination` | 200 prévia | 404 destino sem mês · 400 origem = destino · 404 destino sem renda |
| POST | `/api/v2/cost/import-recurrent` | 201 | 400 corpo inválido · 404 destino sem mês · 400 origem = destino · 404 destino sem renda |
| POST | `/api/v2/file/invoices` | 204 | 400 mês/ano inválido · 400 não é CSV · 400 erro ao ler arquivo |
| GET | `/api/v2/credit-card-expenses` | 200 | — |
| GET | `/api/v2/credit-card-expenses/available-months` | 200 | — |
| GET | `/api/v2/credit-card-expenses/graph/total-amount-by-month` | 200 | 400 mês inválido · 400 início depois do fim |
| GET | `/api/v2/credit-card-expenses/graph/top-expenses-evolution` | 200 | — |
| GET | `/api/v2/credit-card-expenses/percentage` | 200 | — |
| GET | `/api/v2/credit-card-expenses/installment-percentage` | 200 (vazio se sem dados) | — |
| PUT | `/api/v2/credit-card-expenses/reprocessing-descriptions` | 200 | — |
| GET | `/api/v2/description-mappings` | 200 | — |
| GET | `/api/v2/description-mappings/{id}` | 200 | 404 |
| POST | `/api/v2/description-mappings` | 201 | 400 regex/valor/posição |
| PUT | `/api/v2/description-mappings/{id}` | 200 | 404 · 400 regex/valor/posição |
| DELETE | `/api/v2/description-mappings/{id}` | 204 | 404 |
| PUT | `/api/v2/description-mappings/order` | 200 | 400 lista nula/repetida/incompleta |
| POST | `/api/v2/description-mappings/defaults` | 201 | 409 já possui mapeamentos |
| GET | `/api/v2/description-mappings/preview` | 200 | 400 sem description |

Todas as rotas exceto `/api/v2/auth/register` e `/api/v2/auth/login` respondem **401** sem token válido.
