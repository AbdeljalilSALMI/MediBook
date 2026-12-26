-- Inscription des médecins avec validation par l'administrateur.
-- Les médecins déjà présents restent validés.
alter table doctors add column approval_status varchar(20) not null default 'APPROVED'
    check (approval_status in ('PENDING','APPROVED','REJECTED'));
alter table doctors add column license_number varchar(50);
create index idx_doctors_approval_status on doctors(approval_status);
