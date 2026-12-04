CREATE TABLE blueprint (
    id            BIGSERIAL PRIMARY KEY,
    code          VARCHAR(50) NOT NULL UNIQUE,
    name          VARCHAR(100) NOT NULL,
    description   VARCHAR(255),
    business_type VARCHAR(50),
    definition    JSONB NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE company ADD COLUMN blueprint_code VARCHAR(50);

INSERT INTO blueprint (code, name, description, business_type, definition) VALUES
('car-showroom', 'Car Showroom CRM', 'Leads, test drives, negotiation and bookings for car dealers', 'CAR_SHOWROOM',
$j$
{"stages":["Enquiry","Test drive","Negotiation","Booked","Delivered","Lost"],
"fields":[
{"entityType":"LEAD","key":"vehicle_model","label":"Vehicle model","type":"TEXT","required":true},
{"entityType":"LEAD","key":"test_drive_date","label":"Test drive date","type":"DATE","required":false},
{"entityType":"LEAD","key":"fuel_type","label":"Fuel type","type":"DROPDOWN","required":false,"options":["Petrol","Diesel","EV","CNG"]},
{"entityType":"CUSTOMER","key":"budget","label":"Budget","type":"NUMBER","required":false}]}
$j$::jsonb),

('real-estate', 'Real Estate CRM', 'Property enquiries, site visits and deal tracking for agencies', 'REAL_ESTATE',
$j$
{"stages":["Enquiry","Site visit","Negotiation","Deal closed","Lost"],
"fields":[
{"entityType":"LEAD","key":"property_type","label":"Property type","type":"DROPDOWN","required":true,"options":["Flat","Villa","Plot","Shop"]},
{"entityType":"LEAD","key":"site_visit_date","label":"Site visit date","type":"DATE","required":false},
{"entityType":"LEAD","key":"budget","label":"Budget","type":"NUMBER","required":false},
{"entityType":"CUSTOMER","key":"preferred_location","label":"Preferred location","type":"TEXT","required":false}]}
$j$::jsonb),

('gym', 'Gym Management CRM', 'Enquiries, trial sessions and memberships for gyms', 'GYM',
$j$
{"stages":["Enquiry","Trial session","Offer sent","Joined","Lost"],
"fields":[
{"entityType":"LEAD","key":"membership_plan","label":"Membership plan","type":"DROPDOWN","required":false,"options":["Monthly","Quarterly","Yearly"]},
{"entityType":"LEAD","key":"trial_date","label":"Trial date","type":"DATE","required":false},
{"entityType":"LEAD","key":"fitness_goal","label":"Fitness goal","type":"TEXT","required":false},
{"entityType":"CUSTOMER","key":"emergency_contact","label":"Emergency contact","type":"TEXT","required":false}]}
$j$::jsonb),

('education', 'Education CRM', 'Student enquiries, counselling and admissions for institutes', 'EDUCATION',
$j$
{"stages":["Enquiry","Counselling","Application","Admitted","Lost"],
"fields":[
{"entityType":"LEAD","key":"course_interest","label":"Course interest","type":"TEXT","required":true},
{"entityType":"LEAD","key":"preferred_batch","label":"Preferred batch","type":"DROPDOWN","required":false,"options":["Morning","Evening","Weekend"]},
{"entityType":"LEAD","key":"counselling_date","label":"Counselling date","type":"DATE","required":false},
{"entityType":"CUSTOMER","key":"guardian_name","label":"Guardian name","type":"TEXT","required":false}]}
$j$::jsonb);