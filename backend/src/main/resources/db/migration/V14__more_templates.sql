-- Four more ready-made templates, plus the inbox where visitors can ask our team for a new template
-- or for a change to an existing one.

CREATE TABLE template_request (
    id            BIGSERIAL PRIMARY KEY,
    kind          VARCHAR(20) NOT NULL DEFAULT 'NEW_TEMPLATE',
    template_code VARCHAR(50),
    business_type VARCHAR(100) NOT NULL,
    details       TEXT NOT NULL,
    contact_email VARCHAR(150) NOT NULL,
    contact_name  VARCHAR(100),
    status        VARCHAR(20) NOT NULL DEFAULT 'NEW',
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO blueprint (code, name, description, business_type, definition) VALUES
('salon', 'Salon & Spa CRM', 'Bookings, repeat clients and loyalty offers for salons, spas and beauty studios', 'SALON',
$j$
{
 "stages": [
  "Enquiry",
  "Booked",
  "Visited",
  "Repeat client",
  "Lost"
 ],
 "fields": [
  {
   "entityType": "LEAD",
   "key": "service_type",
   "label": "Service",
   "type": "DROPDOWN",
   "required": true,
   "options": [
    "Haircut",
    "Colour",
    "Facial",
    "Spa",
    "Bridal",
    "Nails"
   ]
  },
  {
   "entityType": "LEAD",
   "key": "preferred_stylist",
   "label": "Preferred stylist",
   "type": "TEXT",
   "required": false
  },
  {
   "entityType": "LEAD",
   "key": "appointment_date",
   "label": "Appointment date",
   "type": "DATE",
   "required": false
  },
  {
   "entityType": "CUSTOMER",
   "key": "style_notes",
   "label": "Style notes",
   "type": "TEXT",
   "required": false
  },
  {
   "entityType": "CUSTOMER",
   "key": "birthday",
   "label": "Birthday",
   "type": "DATE",
   "required": false
  }
 ],
 "workflows": [
  {
   "name": "Follow up on new enquiry",
   "trigger": "LEAD_CREATED",
   "taskTitle": "Call {lead} to confirm a booking",
   "dueInDays": 1,
   "assignTo": "LEAD_ASSIGNEE"
  },
  {
   "name": "Appointment reminder",
   "trigger": "LEAD_STAGE_CHANGED",
   "taskTitle": "Send an appointment reminder to {lead}",
   "dueInDays": 1,
   "assignTo": "LEAD_ASSIGNEE",
   "stage": "Booked"
  },
  {
   "name": "Ask for a review",
   "trigger": "LEAD_STAGE_CHANGED",
   "taskTitle": "Ask {lead} for a review and offer the next booking",
   "dueInDays": 2,
   "assignTo": "LEAD_ASSIGNEE",
   "stage": "Visited"
  },
  {
   "name": "Loyalty offer",
   "trigger": "LEAD_STAGE_CHANGED",
   "taskTitle": "Send a loyalty offer to {lead}",
   "dueInDays": 3,
   "assignTo": "LEAD_ASSIGNEE",
   "stage": "Repeat client"
  }
 ],
 "modules": [
  "LEADS",
  "CUSTOMERS",
  "TASKS",
  "PAYMENTS"
 ],
 "labels": {
  "lead": "Enquiry",
  "leads": "Enquiries",
  "customer": "Client",
  "customers": "Clients",
  "payment": "Bill",
  "payments": "Bills"
 },
 "sample": {
  "customers": [
   {
    "name": "Priya Menon",
    "custom": {
     "style_notes": "Prefers a trim, no colour"
    },
    "email": "priya.m@example.com",
    "phone": "9820100001",
    "source": "Referral",
    "daysAgo": 40
   },
   {
    "name": "Neha Arora",
    "custom": {
     "style_notes": "Loves the spa packages"
    },
    "email": "neha.a@example.com",
    "phone": "9820100002",
    "source": "Walk-in",
    "daysAgo": 25
   },
   {
    "name": "Kavya Rao",
    "custom": {
     "style_notes": "Bridal trial done"
    },
    "email": "kavya@example.com",
    "phone": "9820100003",
    "source": "Website",
    "daysAgo": 10
   }
  ],
  "leads": [
   {
    "name": "Ritu Sharma",
    "stage": "Enquiry",
    "daysAgo": 1,
    "custom": {
     "service_type": "Bridal"
    },
    "source": "Website",
    "note": "Wedding in March. Wants a trial first.",
    "phone": "9820100010"
   },
   {
    "name": "Simran Kaur",
    "stage": "Booked",
    "daysAgo": 4,
    "custom": {
     "service_type": "Facial",
     "preferred_stylist": "Meera"
    },
    "source": "Walk-in",
    "touchedDaysAgo": 1,
    "phone": "9820100011"
   },
   {
    "name": "Anjali Pillai",
    "stage": "Visited",
    "daysAgo": 8,
    "custom": {
     "service_type": "Haircut"
    },
    "source": "Walk-in",
    "touchedDaysAgo": 5,
    "note": "Happy with the cut. Ask for a review.",
    "phone": "9820100012"
   },
   {
    "name": "Priya Menon",
    "stage": "Repeat client",
    "daysAgo": 40,
    "custom": {
     "service_type": "Colour"
    },
    "source": "Referral",
    "touchedDaysAgo": 6,
    "customer": "Priya Menon",
    "phone": "9820100001"
   },
   {
    "name": "Neha Arora",
    "stage": "Repeat client",
    "daysAgo": 25,
    "custom": {
     "service_type": "Spa"
    },
    "source": "Walk-in",
    "touchedDaysAgo": 3,
    "customer": "Neha Arora",
    "phone": "9820100002"
   },
   {
    "name": "Divya Shah",
    "stage": "Lost",
    "daysAgo": 18,
    "custom": {
     "service_type": "Nails"
    },
    "source": "Website",
    "touchedDaysAgo": 14,
    "phone": "9820100013"
   }
  ],
  "tasks": [
   {
    "title": "Call Ritu Sharma to confirm a bridal consultation",
    "dueInDays": 0,
    "lead": "Ritu Sharma",
    "status": "OPEN"
   },
   {
    "title": "Send an appointment reminder to Simran Kaur",
    "dueInDays": 1,
    "lead": "Simran Kaur",
    "status": "OPEN"
   },
   {
    "title": "Ask Anjali Pillai for a review",
    "dueInDays": -1,
    "lead": "Anjali Pillai",
    "status": "OPEN"
   },
   {
    "title": "Loyalty offer for Priya Menon",
    "dueInDays": -3,
    "lead": "Priya Menon",
    "status": "DONE"
   }
  ],
  "payments": [
   {
    "amount": 2500,
    "status": "RECEIVED",
    "note": "Hair colour",
    "customer": "Priya Menon",
    "method": "UPI",
    "paidDaysAgo": 6
   },
   {
    "amount": 4000,
    "status": "RECEIVED",
    "note": "Spa package",
    "customer": "Neha Arora",
    "method": "CARD",
    "paidDaysAgo": 3
   },
   {
    "amount": 1800,
    "status": "PENDING",
    "note": "Facial package advance",
    "lead": "Simran Kaur",
    "dueInDays": 3
   }
  ]
 }
}
$j$::jsonb);

INSERT INTO blueprint (code, name, description, business_type, definition) VALUES
('clinic', 'Clinic CRM', 'Appointments, consultations and follow-up reminders for clinics and dental practices', 'CLINIC',
$j$
{
 "stages": [
  "Enquiry",
  "Appointment booked",
  "Consulted",
  "Under treatment",
  "Lost"
 ],
 "fields": [
  {
   "entityType": "LEAD",
   "key": "treatment_type",
   "label": "Treatment",
   "type": "DROPDOWN",
   "required": true,
   "options": [
    "Consultation",
    "Dental",
    "Skin",
    "Physiotherapy",
    "Health check-up"
   ]
  },
  {
   "entityType": "LEAD",
   "key": "preferred_time",
   "label": "Preferred time",
   "type": "DROPDOWN",
   "required": false,
   "options": [
    "Morning",
    "Afternoon",
    "Evening"
   ]
  },
  {
   "entityType": "LEAD",
   "key": "appointment_date",
   "label": "Appointment date",
   "type": "DATE",
   "required": false
  },
  {
   "entityType": "CUSTOMER",
   "key": "emergency_contact",
   "label": "Emergency contact",
   "type": "TEXT",
   "required": false
  },
  {
   "entityType": "CUSTOMER",
   "key": "referred_by",
   "label": "Referred by",
   "type": "TEXT",
   "required": false
  }
 ],
 "workflows": [
  {
   "name": "Follow up on new enquiry",
   "trigger": "LEAD_CREATED",
   "taskTitle": "Call {lead} to book an appointment",
   "dueInDays": 1,
   "assignTo": "LEAD_ASSIGNEE"
  },
  {
   "name": "Appointment reminder",
   "trigger": "LEAD_STAGE_CHANGED",
   "taskTitle": "Send an appointment reminder to {lead}",
   "dueInDays": 1,
   "assignTo": "LEAD_ASSIGNEE",
   "stage": "Appointment booked"
  },
  {
   "name": "Post-consultation check-in",
   "trigger": "LEAD_STAGE_CHANGED",
   "taskTitle": "Check in with {lead} after the consultation",
   "dueInDays": 3,
   "assignTo": "LEAD_ASSIGNEE",
   "stage": "Consulted"
  },
  {
   "name": "Next visit reminder",
   "trigger": "LEAD_STAGE_CHANGED",
   "taskTitle": "Remind {lead} about the next visit",
   "dueInDays": 7,
   "assignTo": "LEAD_ASSIGNEE",
   "stage": "Under treatment"
  }
 ],
 "modules": [
  "LEADS",
  "CUSTOMERS",
  "TASKS",
  "PAYMENTS"
 ],
 "labels": {
  "lead": "Enquiry",
  "leads": "Enquiries",
  "customer": "Patient",
  "customers": "Patients",
  "payment": "Bill",
  "payments": "Bills",
  "task": "Follow-up",
  "tasks": "Follow-ups"
 },
 "sample": {
  "customers": [
   {
    "name": "Mahesh Kulkarni",
    "custom": {
     "emergency_contact": "9812300001",
     "referred_by": "Dr. Rao"
    },
    "email": "mahesh@example.com",
    "phone": "9812300010",
    "source": "Referral",
    "daysAgo": 20
   },
   {
    "name": "Sunita Desai",
    "custom": {
     "emergency_contact": "9812300002"
    },
    "email": "sunita@example.com",
    "phone": "9812300011",
    "source": "Walk-in",
    "daysAgo": 30
   },
   {
    "name": "Rakesh Nair",
    "custom": {
     "referred_by": "Neighbour"
    },
    "email": "rakesh@example.com",
    "phone": "9812300012",
    "source": "Website",
    "daysAgo": 4
   }
  ],
  "leads": [
   {
    "name": "Aarav Bhatt",
    "stage": "Enquiry",
    "daysAgo": 1,
    "custom": {
     "treatment_type": "Consultation",
     "preferred_time": "Evening"
    },
    "source": "Website",
    "phone": "9812300020"
   },
   {
    "name": "Meena Joshi",
    "stage": "Appointment booked",
    "daysAgo": 3,
    "custom": {
     "treatment_type": "Dental",
     "preferred_time": "Morning"
    },
    "source": "Walk-in",
    "touchedDaysAgo": 1,
    "phone": "9812300021"
   },
   {
    "name": "Farhan Ali",
    "stage": "Consulted",
    "daysAgo": 7,
    "custom": {
     "treatment_type": "Skin"
    },
    "source": "Walk-in",
    "touchedDaysAgo": 5,
    "note": "Follow up in a week about the treatment plan.",
    "phone": "9812300022"
   },
   {
    "name": "Mahesh Kulkarni",
    "stage": "Under treatment",
    "daysAgo": 20,
    "custom": {
     "treatment_type": "Physiotherapy",
     "preferred_time": "Morning"
    },
    "source": "Referral",
    "touchedDaysAgo": 2,
    "customer": "Mahesh Kulkarni",
    "phone": "9812300010"
   },
   {
    "name": "Sunita Desai",
    "stage": "Under treatment",
    "daysAgo": 30,
    "custom": {
     "treatment_type": "Dental"
    },
    "source": "Walk-in",
    "touchedDaysAgo": 10,
    "customer": "Sunita Desai",
    "phone": "9812300011"
   },
   {
    "name": "Gaurav Mishra",
    "stage": "Lost",
    "daysAgo": 15,
    "custom": {
     "treatment_type": "Health check-up"
    },
    "source": "Website",
    "touchedDaysAgo": 12,
    "phone": "9812300023"
   }
  ],
  "tasks": [
   {
    "title": "Call Aarav Bhatt to book an appointment",
    "dueInDays": 0,
    "lead": "Aarav Bhatt",
    "status": "OPEN"
   },
   {
    "title": "Send an appointment reminder to Meena Joshi",
    "dueInDays": 1,
    "lead": "Meena Joshi",
    "status": "OPEN"
   },
   {
    "title": "Check in with Farhan Ali after the consultation",
    "dueInDays": -1,
    "lead": "Farhan Ali",
    "status": "OPEN"
   },
   {
    "title": "Billing paperwork for Mahesh Kulkarni",
    "dueInDays": -4,
    "lead": "Mahesh Kulkarni",
    "status": "DONE"
   }
  ],
  "payments": [
   {
    "amount": 1500,
    "status": "RECEIVED",
    "note": "Consultation fee",
    "customer": "Mahesh Kulkarni",
    "method": "UPI",
    "paidDaysAgo": 5
   },
   {
    "amount": 8000,
    "status": "RECEIVED",
    "note": "Treatment instalment",
    "customer": "Sunita Desai",
    "method": "CARD",
    "paidDaysAgo": 12
   },
   {
    "amount": 6000,
    "status": "PENDING",
    "note": "Next instalment",
    "customer": "Sunita Desai",
    "dueInDays": 6
   }
  ]
 }
}
$j$::jsonb);

INSERT INTO blueprint (code, name, description, business_type, definition) VALUES
('travel', 'Travel Agency CRM', 'Trip enquiries, quotes, bookings and post-trip feedback for travel agents and tour operators', 'TRAVEL',
$j$
{
 "stages": [
  "Enquiry",
  "Quote sent",
  "Booked",
  "Travelled",
  "Lost"
 ],
 "fields": [
  {
   "entityType": "LEAD",
   "key": "destination",
   "label": "Destination",
   "type": "TEXT",
   "required": true
  },
  {
   "entityType": "LEAD",
   "key": "trip_type",
   "label": "Trip type",
   "type": "DROPDOWN",
   "required": false,
   "options": [
    "Family",
    "Honeymoon",
    "Group tour",
    "Corporate",
    "Solo"
   ]
  },
  {
   "entityType": "LEAD",
   "key": "travel_date",
   "label": "Travel date",
   "type": "DATE",
   "required": false
  },
  {
   "entityType": "LEAD",
   "key": "group_size",
   "label": "Group size",
   "type": "NUMBER",
   "required": false
  },
  {
   "entityType": "LEAD",
   "key": "budget",
   "label": "Budget",
   "type": "NUMBER",
   "required": false
  },
  {
   "entityType": "CUSTOMER",
   "key": "travel_style",
   "label": "Travel style",
   "type": "TEXT",
   "required": false
  },
  {
   "entityType": "CUSTOMER",
   "key": "whatsapp_number",
   "label": "WhatsApp number",
   "type": "TEXT",
   "required": false
  }
 ],
 "workflows": [
  {
   "name": "Follow up on new enquiry",
   "trigger": "LEAD_CREATED",
   "taskTitle": "Call {lead} to understand the trip plan",
   "dueInDays": 1,
   "assignTo": "LEAD_ASSIGNEE"
  },
  {
   "name": "Chase the quote",
   "trigger": "LEAD_STAGE_CHANGED",
   "taskTitle": "Follow up on the quote with {lead}",
   "dueInDays": 2,
   "assignTo": "LEAD_ASSIGNEE",
   "stage": "Quote sent"
  },
  {
   "name": "Collect documents",
   "trigger": "LEAD_STAGE_CHANGED",
   "taskTitle": "Collect travel documents from {lead}",
   "dueInDays": 3,
   "assignTo": "OWNER",
   "stage": "Booked"
  },
  {
   "name": "Ask for feedback",
   "trigger": "LEAD_STAGE_CHANGED",
   "taskTitle": "Ask {lead} for feedback and a review",
   "dueInDays": 5,
   "assignTo": "LEAD_ASSIGNEE",
   "stage": "Travelled"
  }
 ],
 "modules": [
  "LEADS",
  "CUSTOMERS",
  "TASKS",
  "PAYMENTS"
 ],
 "labels": {
  "lead": "Enquiry",
  "leads": "Enquiries",
  "customer": "Traveller",
  "customers": "Travellers"
 },
 "sample": {
  "customers": [
   {
    "name": "Rahul Khanna",
    "custom": {
     "travel_style": "Prefers beach holidays",
     "whatsapp_number": "9830400001"
    },
    "email": "rahul@example.com",
    "phone": "9830400001",
    "source": "Referral",
    "daysAgo": 40
   },
   {
    "name": "Isha Kapoor",
    "custom": {
     "travel_style": "Loves adventure trips"
    },
    "email": "isha@example.com",
    "phone": "9830400002",
    "source": "Website",
    "daysAgo": 9
   },
   {
    "name": "Manoj Pillai",
    "custom": {
     "travel_style": "Pilgrimage tours"
    },
    "email": "manoj@example.com",
    "phone": "9830400003",
    "source": "Walk-in",
    "daysAgo": 14
   }
  ],
  "leads": [
   {
    "name": "Tushar Jain",
    "stage": "Enquiry",
    "daysAgo": 1,
    "custom": {
     "destination": "Goa",
     "trip_type": "Family",
     "group_size": 4,
     "budget": 120000
    },
    "source": "Website",
    "phone": "9830400010"
   },
   {
    "name": "Nisha Rao",
    "stage": "Quote sent",
    "daysAgo": 5,
    "custom": {
     "destination": "Bali",
     "trip_type": "Honeymoon",
     "group_size": 2,
     "budget": 250000
    },
    "source": "Walk-in",
    "touchedDaysAgo": 2,
    "note": "Wants a private villa. Quote sent on WhatsApp.",
    "phone": "9830400011"
   },
   {
    "name": "Karthik Nair",
    "stage": "Booked",
    "daysAgo": 14,
    "custom": {
     "destination": "Dubai",
     "trip_type": "Family",
     "group_size": 5,
     "budget": 400000
    },
    "source": "Referral",
    "touchedDaysAgo": 4,
    "phone": "9830400012"
   },
   {
    "name": "Rahul Khanna",
    "stage": "Travelled",
    "daysAgo": 40,
    "custom": {
     "destination": "Kerala",
     "trip_type": "Family",
     "group_size": 4,
     "budget": 150000
    },
    "source": "Referral",
    "touchedDaysAgo": 12,
    "customer": "Rahul Khanna",
    "phone": "9830400001"
   },
   {
    "name": "Isha Kapoor",
    "stage": "Booked",
    "daysAgo": 9,
    "custom": {
     "destination": "Manali",
     "trip_type": "Group tour",
     "group_size": 8,
     "budget": 200000
    },
    "source": "Website",
    "touchedDaysAgo": 2,
    "customer": "Isha Kapoor",
    "phone": "9830400002"
   },
   {
    "name": "Deepak Sethi",
    "stage": "Lost",
    "daysAgo": 22,
    "custom": {
     "destination": "Andaman",
     "trip_type": "Solo",
     "group_size": 1,
     "budget": 60000
    },
    "source": "Website",
    "touchedDaysAgo": 18,
    "phone": "9830400013"
   }
  ],
  "tasks": [
   {
    "title": "Call Tushar Jain to understand the trip plan",
    "dueInDays": 0,
    "lead": "Tushar Jain",
    "status": "OPEN"
   },
   {
    "title": "Follow up on the Bali quote with Nisha Rao",
    "dueInDays": 1,
    "lead": "Nisha Rao",
    "status": "OPEN"
   },
   {
    "title": "Collect passport copies from Karthik Nair",
    "dueInDays": -2,
    "lead": "Karthik Nair",
    "status": "OPEN"
   },
   {
    "title": "Post-trip feedback call to Rahul Khanna",
    "dueInDays": -6,
    "lead": "Rahul Khanna",
    "status": "DONE"
   }
  ],
  "payments": [
   {
    "amount": 50000,
    "status": "RECEIVED",
    "note": "Booking advance",
    "customer": "Isha Kapoor",
    "method": "UPI",
    "paidDaysAgo": 7
   },
   {
    "amount": 100000,
    "status": "RECEIVED",
    "note": "Booking advance",
    "lead": "Karthik Nair",
    "method": "BANK_TRANSFER",
    "paidDaysAgo": 10
   },
   {
    "amount": 300000,
    "status": "PENDING",
    "note": "Balance payment",
    "lead": "Karthik Nair",
    "dueInDays": 20
   }
  ]
 }
}
$j$::jsonb);

INSERT INTO blueprint (code, name, description, business_type, definition) VALUES
('repair', 'Repair & Service Centre CRM', 'Job tracking from drop-off to delivery for phone, laptop, appliance and vehicle repair shops', 'REPAIR',
$j$
{
 "stages": [
  "Received",
  "Diagnosed",
  "In repair",
  "Ready for pickup",
  "Delivered",
  "Cancelled"
 ],
 "fields": [
  {
   "entityType": "LEAD",
   "key": "device_type",
   "label": "Device",
   "type": "DROPDOWN",
   "required": true,
   "options": [
    "Phone",
    "Laptop",
    "TV",
    "AC",
    "Washing machine",
    "Other"
   ]
  },
  {
   "entityType": "LEAD",
   "key": "brand",
   "label": "Brand",
   "type": "TEXT",
   "required": false
  },
  {
   "entityType": "LEAD",
   "key": "issue",
   "label": "Issue",
   "type": "TEXT",
   "required": true
  },
  {
   "entityType": "LEAD",
   "key": "estimate",
   "label": "Estimate",
   "type": "NUMBER",
   "required": false
  },
  {
   "entityType": "LEAD",
   "key": "promised_date",
   "label": "Promised date",
   "type": "DATE",
   "required": false
  },
  {
   "entityType": "CUSTOMER",
   "key": "whatsapp_number",
   "label": "WhatsApp number",
   "type": "TEXT",
   "required": false
  },
  {
   "entityType": "CUSTOMER",
   "key": "address",
   "label": "Address",
   "type": "TEXT",
   "required": false
  }
 ],
 "workflows": [
  {
   "name": "Diagnose new job",
   "trigger": "LEAD_CREATED",
   "taskTitle": "Diagnose the device for {lead} and share an estimate",
   "dueInDays": 1,
   "assignTo": "LEAD_ASSIGNEE"
  },
  {
   "name": "Ready for pickup call",
   "trigger": "LEAD_STAGE_CHANGED",
   "taskTitle": "Call {lead} to say the device is ready",
   "dueInDays": 0,
   "assignTo": "LEAD_ASSIGNEE",
   "stage": "Ready for pickup"
  },
  {
   "name": "Delivery feedback",
   "trigger": "LEAD_STAGE_CHANGED",
   "taskTitle": "Ask {lead} for feedback on the repair",
   "dueInDays": 3,
   "assignTo": "LEAD_ASSIGNEE",
   "stage": "Delivered"
  }
 ],
 "modules": [
  "LEADS",
  "CUSTOMERS",
  "TASKS",
  "PAYMENTS"
 ],
 "labels": {
  "lead": "Job",
  "leads": "Jobs"
 },
 "sample": {
  "customers": [
   {
    "name": "Vivek Pandey",
    "custom": {
     "whatsapp_number": "9840500001",
     "address": "Andheri East"
    },
    "email": "vivek@example.com",
    "phone": "9840500001",
    "source": "Walk-in",
    "daysAgo": 7
   },
   {
    "name": "Sheetal Gokhale",
    "custom": {
     "address": "Dadar"
    },
    "email": "sheetal@example.com",
    "phone": "9840500002",
    "source": "Referral",
    "daysAgo": 14
   },
   {
    "name": "Ashok Reddy",
    "custom": {
     "whatsapp_number": "9840500003"
    },
    "email": "ashok@example.com",
    "phone": "9840500003",
    "source": "Walk-in",
    "daysAgo": 30
   }
  ],
  "leads": [
   {
    "name": "Imran Shaikh",
    "stage": "Received",
    "daysAgo": 1,
    "custom": {
     "device_type": "Phone",
     "brand": "Samsung",
     "issue": "Cracked screen",
     "estimate": 4500
    },
    "source": "Walk-in",
    "phone": "9840500010"
   },
   {
    "name": "Pallavi Sen",
    "stage": "Diagnosed",
    "daysAgo": 3,
    "custom": {
     "device_type": "Laptop",
     "brand": "Dell",
     "issue": "Battery drains in an hour",
     "estimate": 6000
    },
    "source": "Walk-in",
    "touchedDaysAgo": 1,
    "note": "Customer approved the estimate by phone.",
    "phone": "9840500011"
   },
   {
    "name": "Ajay Chauhan",
    "stage": "In repair",
    "daysAgo": 5,
    "custom": {
     "device_type": "AC",
     "brand": "LG",
     "issue": "Not cooling",
     "estimate": 3500
    },
    "source": "Walk-in",
    "touchedDaysAgo": 2,
    "phone": "9840500012"
   },
   {
    "name": "Vivek Pandey",
    "stage": "Ready for pickup",
    "daysAgo": 7,
    "custom": {
     "device_type": "TV",
     "brand": "Sony",
     "issue": "No picture",
     "estimate": 8000
    },
    "source": "Walk-in",
    "touchedDaysAgo": 1,
    "customer": "Vivek Pandey",
    "phone": "9840500001"
   },
   {
    "name": "Sheetal Gokhale",
    "stage": "Delivered",
    "daysAgo": 14,
    "custom": {
     "device_type": "Washing machine",
     "brand": "IFB",
     "issue": "Drum not spinning",
     "estimate": 2800
    },
    "source": "Referral",
    "touchedDaysAgo": 6,
    "customer": "Sheetal Gokhale",
    "phone": "9840500002"
   },
   {
    "name": "Kunal Wagh",
    "stage": "Cancelled",
    "daysAgo": 10,
    "custom": {
     "device_type": "Phone",
     "brand": "Apple",
     "issue": "Water damage",
     "estimate": 15000
    },
    "source": "Walk-in",
    "touchedDaysAgo": 8,
    "phone": "9840500013"
   }
  ],
  "tasks": [
   {
    "title": "Diagnose the device for Imran Shaikh and share an estimate",
    "dueInDays": 0,
    "lead": "Imran Shaikh",
    "status": "OPEN"
   },
   {
    "title": "Order the compressor part for Ajay Chauhan",
    "dueInDays": 1,
    "lead": "Ajay Chauhan",
    "status": "OPEN"
   },
   {
    "title": "Call Vivek Pandey to say the device is ready",
    "dueInDays": -1,
    "lead": "Vivek Pandey",
    "status": "OPEN"
   },
   {
    "title": "Delivery receipt for Sheetal Gokhale",
    "dueInDays": -5,
    "lead": "Sheetal Gokhale",
    "status": "DONE"
   }
  ],
  "payments": [
   {
    "amount": 2800,
    "status": "RECEIVED",
    "note": "Repair charges",
    "customer": "Sheetal Gokhale",
    "method": "CASH",
    "paidDaysAgo": 6
   },
   {
    "amount": 8000,
    "status": "PENDING",
    "note": "Payment on pickup",
    "customer": "Vivek Pandey",
    "dueInDays": 2
   },
   {
    "amount": 1500,
    "status": "RECEIVED",
    "note": "Diagnosis advance",
    "lead": "Pallavi Sen",
    "method": "UPI",
    "paidDaysAgo": 1
   }
  ]
 }
}
$j$::jsonb);