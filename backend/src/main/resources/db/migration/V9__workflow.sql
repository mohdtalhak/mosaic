CREATE TABLE workflow_rule (
    id               BIGSERIAL PRIMARY KEY,
    company_id       BIGINT NOT NULL REFERENCES company(id),
    name             VARCHAR(150) NOT NULL,
    trigger_type     VARCHAR(30) NOT NULL,
    trigger_stage_id BIGINT REFERENCES pipeline_stage(id) ON DELETE CASCADE,
    action_type      VARCHAR(30) NOT NULL DEFAULT 'CREATE_TASK',
    task_title       VARCHAR(200) NOT NULL,
    task_description TEXT,
    due_in_days      INT NOT NULL DEFAULT 1,
    assign_to        VARCHAR(30) NOT NULL DEFAULT 'LEAD_ASSIGNEE',
    assign_user_id   BIGINT REFERENCES app_user(id) ON DELETE SET NULL,
    active           BOOLEAN NOT NULL DEFAULT true,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_workflow_rule_company ON workflow_rule(company_id);

-- Give every template its ready-made automation rules
UPDATE blueprint SET definition = jsonb_set(definition, '{workflows}',
$j$
[
{"name":"Follow up on new enquiry","trigger":"LEAD_CREATED","taskTitle":"Call {lead} within 24 hours","dueInDays":1,"assignTo":"LEAD_ASSIGNEE"},
{"name":"Prepare the test drive","trigger":"LEAD_STAGE_CHANGED","stage":"Test drive","taskTitle":"Confirm the test drive slot with {lead}","dueInDays":1,"assignTo":"LEAD_ASSIGNEE"},
{"name":"Collect booking paperwork","trigger":"LEAD_STAGE_CHANGED","stage":"Booked","taskTitle":"Collect booking payment and documents from {lead}","dueInDays":2,"assignTo":"OWNER"},
{"name":"Post-delivery check-in","trigger":"LEAD_STAGE_CHANGED","stage":"Delivered","taskTitle":"Post-delivery feedback call to {lead}","dueInDays":7,"assignTo":"LEAD_ASSIGNEE"}
]
$j$::jsonb)
WHERE code = 'car-showroom';

UPDATE blueprint SET definition = jsonb_set(definition, '{workflows}',
$j$
[
{"name":"Follow up on new enquiry","trigger":"LEAD_CREATED","taskTitle":"Call {lead} within 24 hours","dueInDays":1,"assignTo":"LEAD_ASSIGNEE"},
{"name":"Arrange the site visit","trigger":"LEAD_STAGE_CHANGED","stage":"Site visit","taskTitle":"Confirm the site visit with {lead}","dueInDays":1,"assignTo":"LEAD_ASSIGNEE"},
{"name":"Registration paperwork","trigger":"LEAD_STAGE_CHANGED","stage":"Deal closed","taskTitle":"Complete the registration paperwork for {lead}","dueInDays":3,"assignTo":"OWNER"}
]
$j$::jsonb)
WHERE code = 'real-estate';

UPDATE blueprint SET definition = jsonb_set(definition, '{workflows}',
$j$
[
{"name":"Follow up on new enquiry","trigger":"LEAD_CREATED","taskTitle":"Call {lead} to book a trial session","dueInDays":1,"assignTo":"LEAD_ASSIGNEE"},
{"name":"Follow up after the trial","trigger":"LEAD_STAGE_CHANGED","stage":"Trial session","taskTitle":"Ask {lead} for feedback after the trial","dueInDays":1,"assignTo":"LEAD_ASSIGNEE"},
{"name":"Welcome new member","trigger":"LEAD_STAGE_CHANGED","stage":"Joined","taskTitle":"Send the welcome pack to {lead}","dueInDays":1,"assignTo":"OWNER"}
]
$j$::jsonb)
WHERE code = 'gym';

UPDATE blueprint SET definition = jsonb_set(definition, '{workflows}',
$j$
[
{"name":"Follow up on new enquiry","trigger":"LEAD_CREATED","taskTitle":"Call {lead} and schedule counselling","dueInDays":1,"assignTo":"LEAD_ASSIGNEE"},
{"name":"Send the brochure","trigger":"LEAD_STAGE_CHANGED","stage":"Counselling","taskTitle":"Send the course brochure to {lead}","dueInDays":1,"assignTo":"LEAD_ASSIGNEE"},
{"name":"Collect admission documents","trigger":"LEAD_STAGE_CHANGED","stage":"Admitted","taskTitle":"Collect admission documents from {lead}","dueInDays":3,"assignTo":"OWNER"}
]
$j$::jsonb)
WHERE code = 'education';