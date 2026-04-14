alter table work_item add column linked_review_id bigint null;
alter table work_item add column node_name varchar(128) null;
alter table work_item add column profile_name varchar(128) null;
alter table work_item add column recommended_action varchar(255) null;
alter table work_item add column created_at timestamp not null default current_timestamp;
alter table work_item add column updated_at timestamp not null default current_timestamp;

alter table review_item add column title varchar(255) null;
alter table review_item add column summary varchar(1000) null;
alter table review_item add column linked_run_id bigint null;
alter table review_item add column linked_memory_id bigint null;
alter table review_item add column created_at timestamp not null default current_timestamp;
alter table review_item add column resolved_at timestamp null;
alter table review_item add column resolution_note varchar(255) null;

alter table memory_entry add column created_at timestamp not null default current_timestamp;
alter table memory_entry add column updated_at timestamp not null default current_timestamp;
