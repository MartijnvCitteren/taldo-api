-- 25 vacancies to list, in two employers. Runs after identity-acme.sql, which seeds the employers
-- and their users. A vacancy belongs to an employer, not to a user: every active user of an employer
-- sees all of its vacancies, and nobody sees another employer's.
--
-- The vacancy number is the last part of its id (…-000000000001 is vacancy 1), so the tests can
-- name the vacancies they expect. The columns no test filters on (language, location, hours) are
-- the same for every vacancy. A contact person gets an e-mail address made from their name,
-- because the domain requires one.
delete from vacancy_description_jpa_entity;
delete from vacancy_jpa_entity;

-- =================================================================================================
-- Employer 1: Acme (acme.nl) — vacancies 1-20, numbered in order of creation
--   Anna de Vries, owner, active ............ sees all 20
--   Piet Jansen, waiting for approval ....... sees none: 403
--
-- Deliberate edge cases:
--   3 and 4  are created at the same moment, so they tie when sorted by creation date;
--   5        has a lower-case job title, to prove that filtering and sorting ignore case;
--   7 and 12 sit on the edges of February (Feb 1 00:00 and Feb 28 23:59).
-- =================================================================================================
insert into vacancy_jpa_entity
  (id, employer_id, job_title, category, status, contact_person_name, contact_person_email,
   created_at, last_modified_at, language, country, city, workplace_type, min_hours, max_hours)
select v.id, '0199c9a0-0000-7000-8000-00000000a001', v.job_title, v.category, v.status,
       v.contact_person_name,
       case when v.contact_person_name is not null
            then lower(replace(v.contact_person_name, ' ', '.')) || '@acme.nl' end,
       v.created_at, v.created_at, 'NL', 'NL', 'Amsterdam', 'HYBRID', 32, 40
from (values
  -- id                                  job title                 category                  status       contact person    created at
  ('0199a100-0000-7000-8000-000000000001', 'Backend Engineer',       'ENGINEERING',            'PUBLISHED', 'Sanne de Vries', TIMESTAMP '2026-01-05 09:00:00'),
  ('0199a100-0000-7000-8000-000000000002', 'Frontend Engineer',      'ENGINEERING',            'DRAFT',     'Sanne de Vries', TIMESTAMP '2026-01-06 09:00:00'),
  ('0199a100-0000-7000-8000-000000000003', 'Sales Manager',          'SALES',                  'PUBLISHED', 'Joris Bakker',   TIMESTAMP '2026-01-10 09:00:00'),
  ('0199a100-0000-7000-8000-000000000004', 'Account Manager',        'SALES',                  'DRAFT',     'Joris Bakker',   TIMESTAMP '2026-01-10 09:00:00'),
  ('0199a100-0000-7000-8000-000000000005', 'data engineer',          'ENGINEERING',            'CLOSED',    null,             TIMESTAMP '2026-01-15 09:00:00'),
  ('0199a100-0000-7000-8000-000000000006', 'HR Advisor',             'HUMAN_RESOURCES',        'PUBLISHED', 'Eva Smit',       TIMESTAMP '2026-01-20 09:00:00'),
  ('0199a100-0000-7000-8000-000000000007', 'Financial Controller',   'FINANCE',                'FILLED',    'Eva Smit',       TIMESTAMP '2026-02-01 00:00:00'),
  ('0199a100-0000-7000-8000-000000000008', 'Marketing Lead',         'MARKETING',              'DRAFT',     null,             TIMESTAMP '2026-02-03 09:00:00'),
  ('0199a100-0000-7000-8000-000000000009', 'Customer Support Agent', 'CUSTOMER_SUPPORT',       'PUBLISHED', 'Lotte Mulder',   TIMESTAMP '2026-02-10 09:00:00'),
  ('0199a100-0000-7000-8000-000000000010', 'Warehouse Operator',     'LOGISTICS_SUPPLY_CHAIN', 'PUBLISHED', 'Lotte Mulder',   TIMESTAMP '2026-02-14 09:00:00'),
  ('0199a100-0000-7000-8000-000000000011', 'Chef',                   'HOSPITALITY',            'DRAFT',     null,             TIMESTAMP '2026-02-20 09:00:00'),
  ('0199a100-0000-7000-8000-000000000012', 'Legal Counsel',          'LEGAL',                  'CLOSED',    'Sanne de Vries', TIMESTAMP '2026-02-28 23:59:00'),
  ('0199a100-0000-7000-8000-000000000013', 'Test Engineer',          'ENGINEERING',            'PUBLISHED', 'Daan Visser',    TIMESTAMP '2026-03-01 00:00:00'),
  ('0199a100-0000-7000-8000-000000000014', 'Product Designer',       'DESIGN_CREATIVE',        'DRAFT',     'Daan Visser',    TIMESTAMP '2026-03-05 09:00:00'),
  ('0199a100-0000-7000-8000-000000000015', 'Operations Manager',     'OPERATIONS',             'PUBLISHED', null,             TIMESTAMP '2026-03-10 09:00:00'),
  ('0199a100-0000-7000-8000-000000000016', 'Teacher',                'EDUCATION',              'DRAFT',     null,             TIMESTAMP '2026-03-12 09:00:00'),
  ('0199a100-0000-7000-8000-000000000017', 'Nurse',                  'HEALTHCARE',             'PUBLISHED', 'Eva Smit',       TIMESTAMP '2026-03-15 09:00:00'),
  ('0199a100-0000-7000-8000-000000000018', 'Store Manager',          'RETAIL',                 'FILLED',    null,             TIMESTAMP '2026-03-20 09:00:00'),
  ('0199a100-0000-7000-8000-000000000019', 'Research Scientist',     'SCIENCE_RESEARCH',       'DRAFT',     null,             TIMESTAMP '2026-03-25 09:00:00'),
  ('0199a100-0000-7000-8000-000000000020', 'Site Engineer',          'CONSTRUCTION',           'PUBLISHED', 'Joris Bakker',   TIMESTAMP '2026-03-30 09:00:00')
) as v (id, job_title, category, status, contact_person_name, created_at);

-- =================================================================================================
-- Employer 2: Initech (initech.nl) — vacancies 21-25
--   Bram Visser, owner, active .............. sees these 5 only
--
-- 21 and 22 copy the job titles of Acme's 1 and 3, and 21 has Acme's contact person, so a filter
-- that leaks across employers shows up in Anna's results.
-- =================================================================================================
insert into vacancy_jpa_entity
  (id, employer_id, job_title, category, status, contact_person_name, contact_person_email,
   created_at, last_modified_at, language, country, city, workplace_type, min_hours, max_hours)
select v.id, '0199c9a0-0000-7000-8000-00000000b001', v.job_title, v.category, v.status,
       v.contact_person_name,
       case when v.contact_person_name is not null
            then lower(replace(v.contact_person_name, ' ', '.')) || '@initech.nl' end,
       v.created_at, v.created_at, 'NL', 'NL', 'Amsterdam', 'HYBRID', 32, 40
from (values
  ('0199a100-0000-7000-8000-000000000021', 'Backend Engineer',       'ENGINEERING',            'PUBLISHED', 'Sanne de Vries', TIMESTAMP '2026-01-05 09:00:00'),
  ('0199a100-0000-7000-8000-000000000022', 'Sales Manager',          'SALES',                  'DRAFT',     null,             TIMESTAMP '2026-01-07 09:00:00'),
  ('0199a100-0000-7000-8000-000000000023', 'DevOps Engineer',        'ENGINEERING',            'PUBLISHED', null,             TIMESTAMP '2026-02-01 09:00:00'),
  ('0199a100-0000-7000-8000-000000000024', 'HR Advisor',             'HUMAN_RESOURCES',        'DRAFT',     null,             TIMESTAMP '2026-02-15 09:00:00'),
  ('0199a100-0000-7000-8000-000000000025', 'Chef',                   'HOSPITALITY',            'CLOSED',    null,             TIMESTAMP '2026-03-01 09:00:00')
) as v (id, job_title, category, status, contact_person_name, created_at);
