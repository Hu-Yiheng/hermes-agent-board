alter table memory_entry add column source_key varchar(255);

update memory_entry
set source_key = cast(id as varchar(255))
where source_key is null;

alter table memory_entry alter column source_key set not null;
alter table memory_entry add constraint uk_memory_entry_profile_source_key unique (profile_id, source, source_key);
