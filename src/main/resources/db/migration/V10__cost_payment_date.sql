alter table cost
    add column payment_date date;

create index idx_cost_user_payment_date on cost (user_id, payment_date);
