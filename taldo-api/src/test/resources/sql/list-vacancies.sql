-- 25 vacancies to list: 20 of Acme (ids ending 01-20) and 5 of Initech (21-25). Initech has titles
-- and a contact person that Acme also has, so a filter that leaks across companies shows up.
-- Deliberate edge cases:
-- - 03 and 04 are created at the same moment, so they tie when sorted by creation date;
-- - 05 has a lower-case job title, to prove that filtering and sorting on it ignore case;
-- - 07 (Feb 1, 00:00) and 12 (Feb 28, 23:59) sit on the edges of February.
-- The common columns (language, location, hours) are the same for every vacancy: no test filters
-- on them. A contact person gets an e-mail address made from their name, as the domain requires one. Runs after identity-acme.sql, which seeds the companies and their users.
delete from vacancy_description_jpa_entity;
delete from vacancy_jpa_entity;

insert into vacancy_jpa_entity
  (id, company_id, job_title, category, status, contact_person_name, created_at, last_modified_at,
   contact_person_email, language, country, city, workplace_type, min_hours, max_hours)
select v.id, v.company_id, v.job_title, v.category, v.status, v.contact_person_name, v.created_at,
       v.last_modified_at,
       case when v.contact_person_name is not null
            then lower(replace(v.contact_person_name, ' ', '.')) || '@example.nl' end,
       'NL', 'NL', 'Amsterdam', 'HYBRID', 32, 40
from (values
  ('0199a100-0000-7000-8000-000000000001', '0199c9a0-0000-7000-8000-00000000a001', 'Backend Engineer', 'ENGINEERING', 'PUBLISHED', 'Sanne de Vries',
   TIMESTAMP '2026-01-05 09:00:00', TIMESTAMP '2026-01-05 09:00:00'),
  ('0199a100-0000-7000-8000-000000000002', '0199c9a0-0000-7000-8000-00000000a001', 'Frontend Engineer', 'ENGINEERING', 'DRAFT', 'Sanne de Vries',
   TIMESTAMP '2026-01-06 09:00:00', TIMESTAMP '2026-01-06 09:00:00'),
  ('0199a100-0000-7000-8000-000000000003', '0199c9a0-0000-7000-8000-00000000a001', 'Sales Manager', 'SALES', 'PUBLISHED', 'Joris Bakker',
   TIMESTAMP '2026-01-10 09:00:00', TIMESTAMP '2026-01-10 09:00:00'),
  ('0199a100-0000-7000-8000-000000000004', '0199c9a0-0000-7000-8000-00000000a001', 'Account Manager', 'SALES', 'DRAFT', 'Joris Bakker',
   TIMESTAMP '2026-01-10 09:00:00', TIMESTAMP '2026-01-10 09:00:00'),
  ('0199a100-0000-7000-8000-000000000005', '0199c9a0-0000-7000-8000-00000000a001', 'data engineer', 'ENGINEERING', 'CLOSED', null,
   TIMESTAMP '2026-01-15 09:00:00', TIMESTAMP '2026-01-15 09:00:00'),
  ('0199a100-0000-7000-8000-000000000006', '0199c9a0-0000-7000-8000-00000000a001', 'HR Advisor', 'HUMAN_RESOURCES', 'PUBLISHED', 'Eva Smit',
   TIMESTAMP '2026-01-20 09:00:00', TIMESTAMP '2026-01-20 09:00:00'),
  ('0199a100-0000-7000-8000-000000000007', '0199c9a0-0000-7000-8000-00000000a001', 'Financial Controller', 'FINANCE', 'FILLED', 'Eva Smit',
   TIMESTAMP '2026-02-01 00:00:00', TIMESTAMP '2026-02-01 00:00:00'),
  ('0199a100-0000-7000-8000-000000000008', '0199c9a0-0000-7000-8000-00000000a001', 'Marketing Lead', 'MARKETING', 'DRAFT', null,
   TIMESTAMP '2026-02-03 09:00:00', TIMESTAMP '2026-02-03 09:00:00'),
  ('0199a100-0000-7000-8000-000000000009', '0199c9a0-0000-7000-8000-00000000a001', 'Customer Support Agent', 'CUSTOMER_SUPPORT', 'PUBLISHED', 'Lotte Mulder',
   TIMESTAMP '2026-02-10 09:00:00', TIMESTAMP '2026-02-10 09:00:00'),
  ('0199a100-0000-7000-8000-000000000010', '0199c9a0-0000-7000-8000-00000000a001', 'Warehouse Operator', 'LOGISTICS_SUPPLY_CHAIN', 'PUBLISHED', 'Lotte Mulder',
   TIMESTAMP '2026-02-14 09:00:00', TIMESTAMP '2026-02-14 09:00:00'),
  ('0199a100-0000-7000-8000-000000000011', '0199c9a0-0000-7000-8000-00000000a001', 'Chef', 'HOSPITALITY', 'DRAFT', null,
   TIMESTAMP '2026-02-20 09:00:00', TIMESTAMP '2026-02-20 09:00:00'),
  ('0199a100-0000-7000-8000-000000000012', '0199c9a0-0000-7000-8000-00000000a001', 'Legal Counsel', 'LEGAL', 'CLOSED', 'Sanne de Vries',
   TIMESTAMP '2026-02-28 23:59:00', TIMESTAMP '2026-02-28 23:59:00'),
  ('0199a100-0000-7000-8000-000000000013', '0199c9a0-0000-7000-8000-00000000a001', 'Test Engineer', 'ENGINEERING', 'PUBLISHED', 'Daan Visser',
   TIMESTAMP '2026-03-01 00:00:00', TIMESTAMP '2026-03-01 00:00:00'),
  ('0199a100-0000-7000-8000-000000000014', '0199c9a0-0000-7000-8000-00000000a001', 'Product Designer', 'DESIGN_CREATIVE', 'DRAFT', 'Daan Visser',
   TIMESTAMP '2026-03-05 09:00:00', TIMESTAMP '2026-03-05 09:00:00'),
  ('0199a100-0000-7000-8000-000000000015', '0199c9a0-0000-7000-8000-00000000a001', 'Operations Manager', 'OPERATIONS', 'PUBLISHED', null,
   TIMESTAMP '2026-03-10 09:00:00', TIMESTAMP '2026-03-10 09:00:00'),
  ('0199a100-0000-7000-8000-000000000016', '0199c9a0-0000-7000-8000-00000000a001', 'Teacher', 'EDUCATION', 'DRAFT', null,
   TIMESTAMP '2026-03-12 09:00:00', TIMESTAMP '2026-03-12 09:00:00'),
  ('0199a100-0000-7000-8000-000000000017', '0199c9a0-0000-7000-8000-00000000a001', 'Nurse', 'HEALTHCARE', 'PUBLISHED', 'Eva Smit',
   TIMESTAMP '2026-03-15 09:00:00', TIMESTAMP '2026-03-15 09:00:00'),
  ('0199a100-0000-7000-8000-000000000018', '0199c9a0-0000-7000-8000-00000000a001', 'Store Manager', 'RETAIL', 'FILLED', null,
   TIMESTAMP '2026-03-20 09:00:00', TIMESTAMP '2026-03-20 09:00:00'),
  ('0199a100-0000-7000-8000-000000000019', '0199c9a0-0000-7000-8000-00000000a001', 'Research Scientist', 'SCIENCE_RESEARCH', 'DRAFT', null,
   TIMESTAMP '2026-03-25 09:00:00', TIMESTAMP '2026-03-25 09:00:00'),
  ('0199a100-0000-7000-8000-000000000020', '0199c9a0-0000-7000-8000-00000000a001', 'Site Engineer', 'CONSTRUCTION', 'PUBLISHED', 'Joris Bakker',
   TIMESTAMP '2026-03-30 09:00:00', TIMESTAMP '2026-03-30 09:00:00'),
  ('0199a100-0000-7000-8000-000000000021', '0199c9a0-0000-7000-8000-00000000b001', 'Backend Engineer', 'ENGINEERING', 'PUBLISHED', 'Sanne de Vries',
   TIMESTAMP '2026-01-05 09:00:00', TIMESTAMP '2026-01-05 09:00:00'),
  ('0199a100-0000-7000-8000-000000000022', '0199c9a0-0000-7000-8000-00000000b001', 'Sales Manager', 'SALES', 'DRAFT', null,
   TIMESTAMP '2026-01-07 09:00:00', TIMESTAMP '2026-01-07 09:00:00'),
  ('0199a100-0000-7000-8000-000000000023', '0199c9a0-0000-7000-8000-00000000b001', 'DevOps Engineer', 'ENGINEERING', 'PUBLISHED', null,
   TIMESTAMP '2026-02-01 09:00:00', TIMESTAMP '2026-02-01 09:00:00'),
  ('0199a100-0000-7000-8000-000000000024', '0199c9a0-0000-7000-8000-00000000b001', 'HR Advisor', 'HUMAN_RESOURCES', 'DRAFT', null,
   TIMESTAMP '2026-02-15 09:00:00', TIMESTAMP '2026-02-15 09:00:00'),
  ('0199a100-0000-7000-8000-000000000025', '0199c9a0-0000-7000-8000-00000000b001', 'Chef', 'HOSPITALITY', 'CLOSED', null,
   TIMESTAMP '2026-03-01 09:00:00', TIMESTAMP '2026-03-01 09:00:00')
) as v (id, company_id, job_title, category, status, contact_person_name, created_at, last_modified_at);
