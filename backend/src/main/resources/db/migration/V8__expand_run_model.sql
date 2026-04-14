alter table run add column external_run_id varchar(128);
alter table run add column updated_at timestamp null;

update run
set external_run_id = cast(id as varchar(128))
where external_run_id is null;

alter table run alter column external_run_id set not null;
alter table run add constraint uk_run_profile_external_id unique (profile_id, external_run_id);

alter table run_event add column event_category varchar(32) not null default 'TIMELINE';
alter table run_event add column event_level varchar(16) not null default 'INFO';
