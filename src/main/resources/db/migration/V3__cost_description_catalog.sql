-- Catálogo de descrições (categorias) de custo por usuário
create table cost_description (
    id bigint not null auto_increment,
    user_id bigint not null,
    name varchar(255) not null,
    normalized_name varchar(255) not null,
    primary key (id)
) engine=InnoDB;

alter table cost_description
    add constraint uk_cost_description_user_normalized_name unique (user_id, normalized_name);

alter table cost_description
    add constraint fk_cost_description_user foreign key (user_id) references users (id);

-- Popula o catálogo com as descrições já usadas nos custos existentes
insert into cost_description (user_id, name, normalized_name)
select c.user_id,
       min(regexp_replace(trim(c.description), ' +', ' ')),
       lower(regexp_replace(trim(c.description), ' +', ' '))
from cost c
group by c.user_id, lower(regexp_replace(trim(c.description), ' +', ' '));

-- Vincula cada custo à sua descrição do catálogo
alter table cost
    add column cost_description_id bigint;

update cost
set cost_description_id = (
    select cd.id
    from cost_description cd
    where cd.user_id = cost.user_id
      and cd.normalized_name = lower(regexp_replace(trim(cost.description), ' +', ' '))
);

alter table cost
    add constraint fk_cost_cost_description foreign key (cost_description_id) references cost_description (id);

create index idx_cost_cost_description on cost (cost_description_id);
