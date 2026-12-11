-- Catálogo de pessoas que usam o cartão/dividem custos com o usuário
create table cost_share_person (
    id bigint not null auto_increment,
    user_id bigint not null,
    name varchar(255) not null,
    normalized_name varchar(255) not null,
    primary key (id)
) engine=InnoDB;

alter table cost_share_person
    add constraint uk_cost_share_person_user_normalized_name unique (user_id, normalized_name);

alter table cost_share_person
    add constraint fk_cost_share_person_user foreign key (user_id) references users (id);

-- Parte de um custo que pertence a outra pessoa (e que ela deve reembolsar ao usuário)
create table cost_share (
    id bigint not null auto_increment,
    cost_id bigint not null,
    person_id bigint not null,
    amount decimal(15,2) not null,
    reimbursed bit not null,
    primary key (id)
) engine=InnoDB;

alter table cost_share
    add constraint uk_cost_share_cost_person unique (cost_id, person_id);

alter table cost_share
    add constraint fk_cost_share_cost foreign key (cost_id) references cost (id) on delete cascade;

alter table cost_share
    add constraint fk_cost_share_person foreign key (person_id) references cost_share_person (id);

create index idx_cost_share_person on cost_share (person_id);
