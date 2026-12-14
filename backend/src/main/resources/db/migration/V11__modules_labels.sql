ALTER TABLE company ADD COLUMN modules JSONB NOT NULL DEFAULT '["LEADS","CUSTOMERS","TASKS","PAYMENTS"]'::jsonb;
ALTER TABLE company ADD COLUMN labels  JSONB NOT NULL DEFAULT '{}'::jsonb;

-- Each template decides which modules are on and what things are called
UPDATE blueprint SET definition = definition ||
$j$
{"modules":["LEADS","CUSTOMERS","TASKS","PAYMENTS"],
 "labels":{"lead":"Enquiry","leads":"Enquiries"}}
$j$::jsonb
WHERE code = 'car-showroom';

UPDATE blueprint SET definition = definition ||
$j$
{"modules":["LEADS","CUSTOMERS","TASKS","PAYMENTS"],
 "labels":{"lead":"Enquiry","leads":"Enquiries","customer":"Client","customers":"Clients"}}
$j$::jsonb
WHERE code = 'real-estate';

UPDATE blueprint SET definition = definition ||
$j$
{"modules":["LEADS","CUSTOMERS","TASKS","PAYMENTS"],
 "labels":{"lead":"Enquiry","leads":"Enquiries","customer":"Member","customers":"Members","payment":"Fee","payments":"Fees"}}
$j$::jsonb
WHERE code = 'gym';

UPDATE blueprint SET definition = definition ||
$j$
{"modules":["LEADS","CUSTOMERS","TASKS","PAYMENTS"],
 "labels":{"lead":"Enquiry","leads":"Enquiries","customer":"Student","customers":"Students","payment":"Fee","payments":"Fees","task":"Follow-up","tasks":"Follow-ups"}}
$j$::jsonb
WHERE code = 'education';

-- Companies that already use a template get its modules and labels too
UPDATE company c
SET modules = COALESCE(b.definition->'modules', c.modules),
    labels  = COALESCE(b.definition->'labels',  c.labels)
FROM blueprint b
WHERE b.code = c.blueprint_code;