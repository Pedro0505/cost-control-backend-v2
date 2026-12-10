# Migrations de banco (Flyway)

O schema do banco é versionado com **Flyway**. O Hibernate não cria nem altera tabelas: em todos os profiles `spring.jpa.hibernate.ddl-auto=validate`, ou seja, na subida a aplicação só confere se as entidades batem com o banco e **não sobe** se houver divergência.

## Onde ficam

```
src/main/resources/db/migration/
  V1__baseline.sql                          schema existente antes do versionamento
  V2__soft_delete_contratos_e_recalculo.sql deleted_at, manual_amount, archived_contract_id
```

Na subida, o Flyway aplica em ordem as versões que ainda não estão na tabela `flyway_schema_history` do banco.

## Comandos do Flyway (plugin Maven)

A aplicação já roda o `migrate` sozinha ao subir. Os comandos abaixo servem para inspecionar ou agir no banco sem subir a aplicação. A conexão é passada por parâmetro (troque o nome do banco e a senha):

```bash
./mvnw flyway:info '-Dflyway.url=jdbc:mysql://localhost:3306/cost_control_dev_v2?allowPublicKeyRetrieval=true' '-Dflyway.user=root' '-Dflyway.password=SUA_SENHA'
```

No PowerShell, cada `-D...` precisa ficar inteiro entre aspas simples (senão ele quebra o argumento no `.`) e a URL não pode ter `&` (o `mvnw.cmd` repassa para o `cmd`, que trata `&` como separador de comandos).

| Comando | Para que serve |
|---|---|
| `flyway:info` | Lista as migrations e o estado de cada uma (aplicada, pendente, com falha). |
| `flyway:validate` | Confere se os arquivos batem com o que já foi aplicado (checksums). |
| `flyway:migrate` | Aplica as migrations pendentes. |
| `flyway:repair` | Remove do histórico as migrations que falharam e realinha checksums. Use depois de desfazer à mão o que uma migration com falha deixou pela metade. |
| `flyway:baseline` | Marca um banco existente como estando na versão 1, sem rodar nada. Normalmente não é necessário (o `baseline-on-migrate` já faz isso). |
| `flyway:clean` | **Desabilitado** de propósito (`cleanDisabled=true`): apagaria todas as tabelas. |

## Como criar uma migration nova

1. Crie `V{próximo número}__{descricao_em_snake_case}.sql` em `db/migration` (dois underscores depois do número). Ex.: `V3__adiciona_categoria_no_custo.sql`.
2. Escreva SQL de **MySQL** (é o que roda em dev e prod). Os testes rodam o mesmo arquivo no H2 em modo MySQL, então evite recursos muito específicos do MySQL que o H2 não entende.
3. Altere a entidade JPA correspondente para bater com o novo schema.
4. Rode `./mvnw test`: os testes aplicam todas as migrations do zero e o `validate` do Hibernate acusa qualquer diferença entre migration e entidade.

### Regras
- **Nunca edite** uma migration que já rodou em algum banco. O Flyway guarda o checksum e a aplicação não sobe se o arquivo mudar. Para corrigir, crie uma migration nova.
- Uma migration = uma mudança coesa. Não reaproveite números.
- Desfazer algo também é uma migration nova (a versão gratuita do Flyway não tem rollback automático).
- Para colunas novas `NOT NULL` em tabelas com dados, crie como nula, preencha com `UPDATE` e só depois aplique o `NOT NULL`, tudo na mesma migration.

## Primeira subida em cada ambiente

Configuração comum (`application.properties`):
```
spring.flyway.baseline-on-migrate=true
spring.flyway.baseline-version=1
```

| Banco | O que acontece na primeira subida |
|---|---|
| Vazio (novo ambiente, testes) | Aplica V1 e V2. |
| Já existente, sem `flyway_schema_history` (prod) | Marca a **V1 como já aplicada** (baseline) e aplica só a V2 em diante. |
| Já versionado | Aplica apenas as versões pendentes. |

### Produção — passo a passo
1. Faça backup: `mysqldump --single-transaction cost_control_v2 > backup.sql`.
2. Confirme que o banco está no schema da V1 (sem as colunas `deleted_at`, `manual_amount`, `archived_contract_id`). Se você já criou essas colunas manualmente, apague-as antes ou use `spring.flyway.baseline-version=2` **apenas nessa primeira subida**.
3. Suba a aplicação. No log devem aparecer `Creating Schema History table`, `Successfully baselined schema with version: 1` e `Migrating schema ... to version "2 - soft delete contratos e recalculo"`.
4. Se a aplicação falhar no `validate` do Hibernate, o banco de prod tinha divergências em relação à V1. Compare e corrija com uma migration nova.

### Desenvolvimento local
O banco `cost_control_dev_v2` usava `ddl-auto=update`, então pode já ter as colunas da V2. Nesse caso a V2 falha com "Duplicate column". Escolha uma opção:
- apagar e recriar o banco de dev (o Flyway aplica V1 e V2 do zero), ou
- subir uma vez com `spring.flyway.baseline-version=2` e depois voltar para `1`.
