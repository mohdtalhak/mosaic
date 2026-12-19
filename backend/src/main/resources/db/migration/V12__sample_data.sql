-- Sample data that a template can load into a brand-new, empty company.
-- Used by POST /api/blueprints/{code}/apply?sampleData=true and by register-company with sampleData: true.
-- Dates are relative (daysAgo, dueInDays), so the demo data always looks fresh.

UPDATE blueprint SET definition = definition ||
$j$
{
 "sample": {
  "customers": [
   {
    "name": "Sana Sheikh",
    "custom": {
     "budget": 1200000
    },
    "email": "sana@example.com",
    "phone": "9876500004",
    "source": "Walk-in",
    "daysAgo": 5
   },
   {
    "name": "Karan Desai",
    "custom": {
     "budget": 900000
    },
    "email": "karan@example.com",
    "phone": "9876500005",
    "source": "Website",
    "daysAgo": 25
   },
   {
    "name": "Meera Kapoor",
    "custom": {
     "budget": 750000
    },
    "email": "meera@example.com",
    "phone": "9876500009",
    "source": "Referral",
    "daysAgo": 3
   }
  ],
  "leads": [
   {
    "name": "Amit Verma",
    "stage": "Enquiry",
    "daysAgo": 1,
    "custom": {
     "vehicle_model": "Creta",
     "fuel_type": "Diesel"
    },
    "source": "Walk-in",
    "note": "Wants a diesel Creta, budget around 15 lakh.",
    "email": "amit@example.com",
    "phone": "9876500001"
   },
   {
    "name": "Neha Kulkarni",
    "stage": "Test drive",
    "daysAgo": 3,
    "custom": {
     "vehicle_model": "Seltos",
     "fuel_type": "Petrol"
    },
    "source": "Website",
    "touchedDaysAgo": 1,
    "note": "Prefers the automatic. Send the on-road price.",
    "email": "neha@example.com",
    "phone": "9876500002"
   },
   {
    "name": "Rohan Mehta",
    "stage": "Negotiation",
    "daysAgo": 6,
    "custom": {
     "vehicle_model": "Brezza",
     "fuel_type": "CNG"
    },
    "source": "Referral",
    "touchedDaysAgo": 5,
    "note": "Asking for Rs 30,000 off.",
    "phone": "9876500003"
   },
   {
    "name": "Sana Sheikh",
    "stage": "Booked",
    "daysAgo": 12,
    "custom": {
     "vehicle_model": "Nexon",
     "fuel_type": "EV"
    },
    "source": "Walk-in",
    "touchedDaysAgo": 4,
    "customer": "Sana Sheikh",
    "phone": "9876500004"
   },
   {
    "name": "Karan Desai",
    "stage": "Delivered",
    "daysAgo": 30,
    "custom": {
     "vehicle_model": "Venue",
     "fuel_type": "Petrol"
    },
    "source": "Website",
    "touchedDaysAgo": 10,
    "customer": "Karan Desai",
    "phone": "9876500005"
   },
   {
    "name": "Vikram Joshi",
    "stage": "Lost",
    "daysAgo": 20,
    "custom": {
     "vehicle_model": "Creta",
     "fuel_type": "Diesel"
    },
    "source": "Referral",
    "touchedDaysAgo": 15,
    "phone": "9876500006"
   }
  ],
  "tasks": [
   {
    "title": "Call Amit Verma about a test drive",
    "dueInDays": 0,
    "lead": "Amit Verma",
    "status": "OPEN"
   },
   {
    "title": "Send the Seltos quote to Neha Kulkarni",
    "dueInDays": 1,
    "lead": "Neha Kulkarni",
    "status": "OPEN"
   },
   {
    "title": "Follow up with Rohan Mehta on price",
    "dueInDays": -2,
    "lead": "Rohan Mehta",
    "status": "OPEN"
   },
   {
    "title": "Delivery paperwork for Karan Desai",
    "dueInDays": -10,
    "lead": "Karan Desai",
    "status": "DONE"
   }
  ],
  "payments": [
   {
    "amount": 50000,
    "status": "RECEIVED",
    "note": "Booking amount",
    "customer": "Sana Sheikh",
    "method": "UPI",
    "paidDaysAgo": 10
   },
   {
    "amount": 450000,
    "status": "PENDING",
    "note": "Balance before delivery",
    "customer": "Sana Sheikh",
    "dueInDays": 7
   },
   {
    "amount": 600000,
    "status": "RECEIVED",
    "note": "Final payment",
    "customer": "Karan Desai",
    "method": "BANK_TRANSFER",
    "paidDaysAgo": 20
   }
  ]
 }
}
$j$::jsonb
WHERE code = 'car-showroom';

UPDATE blueprint SET definition = definition ||
$j$
{
 "sample": {
  "customers": [
   {
    "name": "Farah Khan",
    "custom": {
     "preferred_location": "Andheri"
    },
    "email": "farah@example.com",
    "phone": "9123400004",
    "source": "Referral",
    "daysAgo": 25
   },
   {
    "name": "Ramesh Naik",
    "custom": {
     "preferred_location": "Thane"
    },
    "email": "ramesh@example.com",
    "phone": "9123400006",
    "source": "Website",
    "daysAgo": 8
   },
   {
    "name": "Pooja Nair",
    "custom": {
     "preferred_location": "Bandra"
    },
    "email": "pooja@example.com",
    "phone": "9123400007",
    "source": "Walk-in",
    "daysAgo": 3
   }
  ],
  "leads": [
   {
    "name": "Suresh Patil",
    "stage": "Enquiry",
    "daysAgo": 2,
    "custom": {
     "property_type": "Flat",
     "budget": 6500000
    },
    "source": "Website",
    "note": "Looking for a 2 BHK near the station.",
    "email": "suresh@example.com",
    "phone": "9123400001"
   },
   {
    "name": "Anjali Menon",
    "stage": "Site visit",
    "daysAgo": 5,
    "custom": {
     "property_type": "Villa",
     "budget": 18000000
    },
    "source": "Referral",
    "touchedDaysAgo": 1,
    "note": "Wants a villa with a garden. Site visit planned.",
    "phone": "9123400002"
   },
   {
    "name": "Dinesh Gupta",
    "stage": "Negotiation",
    "daysAgo": 9,
    "custom": {
     "property_type": "Plot",
     "budget": 4200000
    },
    "source": "Walk-in",
    "touchedDaysAgo": 6,
    "phone": "9123400003"
   },
   {
    "name": "Farah Khan",
    "stage": "Deal closed",
    "daysAgo": 25,
    "custom": {
     "property_type": "Flat",
     "budget": 9500000
    },
    "source": "Referral",
    "touchedDaysAgo": 8,
    "customer": "Farah Khan",
    "phone": "9123400004"
   },
   {
    "name": "Mohit Jain",
    "stage": "Lost",
    "daysAgo": 18,
    "custom": {
     "property_type": "Shop",
     "budget": 3000000
    },
    "source": "Website",
    "touchedDaysAgo": 12,
    "phone": "9123400005"
   },
   {
    "name": "Kavita Rao",
    "stage": "Enquiry",
    "daysAgo": 1,
    "custom": {
     "property_type": "Flat",
     "budget": 5200000
    },
    "source": "Website",
    "phone": "9123400008"
   }
  ],
  "tasks": [
   {
    "title": "Call Suresh Patil within 24 hours",
    "dueInDays": 0,
    "lead": "Suresh Patil",
    "status": "OPEN"
   },
   {
    "title": "Arrange the site visit for Anjali Menon",
    "dueInDays": 3,
    "lead": "Anjali Menon",
    "status": "OPEN"
   },
   {
    "title": "Send plot documents to Dinesh Gupta",
    "dueInDays": -1,
    "lead": "Dinesh Gupta",
    "status": "OPEN"
   },
   {
    "title": "Registration paperwork for Farah Khan",
    "dueInDays": -5,
    "lead": "Farah Khan",
    "status": "DONE"
   }
  ],
  "payments": [
   {
    "amount": 100000,
    "status": "RECEIVED",
    "note": "Token amount",
    "customer": "Farah Khan",
    "method": "CASH",
    "paidDaysAgo": 20
   },
   {
    "amount": 900000,
    "status": "PENDING",
    "note": "Second instalment",
    "customer": "Farah Khan",
    "dueInDays": 10
   }
  ]
 }
}
$j$::jsonb
WHERE code = 'real-estate';

UPDATE blueprint SET definition = definition ||
$j$
{
 "sample": {
  "customers": [
   {
    "name": "Arjun Rao",
    "custom": {
     "emergency_contact": "9876501111"
    },
    "email": "arjun@example.com",
    "phone": "9876501001",
    "source": "Walk-in",
    "daysAgo": 15
   },
   {
    "name": "Priyanka Shah",
    "custom": {
     "emergency_contact": "9876502222"
    },
    "email": "priyanka@example.com",
    "phone": "9876501002",
    "source": "Referral",
    "daysAgo": 3
   },
   {
    "name": "Imran Qureshi",
    "custom": {
     "emergency_contact": "9876503333"
    },
    "email": "imran@example.com",
    "phone": "9876501003",
    "source": "Website",
    "daysAgo": 40
   }
  ],
  "leads": [
   {
    "name": "Rahul Verma",
    "stage": "Enquiry",
    "daysAgo": 1,
    "custom": {
     "fitness_goal": "Weight loss"
    },
    "source": "Website",
    "phone": "9876501010"
   },
   {
    "name": "Sneha Iyer",
    "stage": "Trial session",
    "daysAgo": 3,
    "custom": {
     "membership_plan": "Quarterly",
     "fitness_goal": "Strength training"
    },
    "source": "Referral",
    "touchedDaysAgo": 1,
    "note": "Enjoyed the trial. Asking about the quarterly plan.",
    "phone": "9876501011"
   },
   {
    "name": "Vishal Pawar",
    "stage": "Offer sent",
    "daysAgo": 6,
    "custom": {
     "membership_plan": "Yearly",
     "fitness_goal": "General fitness"
    },
    "source": "Walk-in",
    "touchedDaysAgo": 5,
    "phone": "9876501012"
   },
   {
    "name": "Arjun Rao",
    "stage": "Joined",
    "daysAgo": 15,
    "custom": {
     "membership_plan": "Yearly",
     "fitness_goal": "Muscle gain"
    },
    "source": "Walk-in",
    "touchedDaysAgo": 14,
    "customer": "Arjun Rao",
    "phone": "9876501001"
   },
   {
    "name": "Priyanka Shah",
    "stage": "Joined",
    "daysAgo": 3,
    "custom": {
     "membership_plan": "Monthly",
     "fitness_goal": "Yoga and flexibility"
    },
    "source": "Referral",
    "touchedDaysAgo": 3,
    "customer": "Priyanka Shah",
    "phone": "9876501002"
   },
   {
    "name": "Nikhil Jain",
    "stage": "Lost",
    "daysAgo": 20,
    "custom": {
     "fitness_goal": "Weight loss"
    },
    "source": "Website",
    "touchedDaysAgo": 16,
    "phone": "9876501013"
   }
  ],
  "tasks": [
   {
    "title": "Call Rahul Verma to book a trial session",
    "dueInDays": 0,
    "lead": "Rahul Verma",
    "status": "OPEN"
   },
   {
    "title": "Ask Sneha Iyer for feedback after the trial",
    "dueInDays": 1,
    "lead": "Sneha Iyer",
    "status": "OPEN"
   },
   {
    "title": "Send the yearly offer to Vishal Pawar",
    "dueInDays": -1,
    "lead": "Vishal Pawar",
    "status": "OPEN"
   },
   {
    "title": "Welcome pack for Arjun Rao",
    "dueInDays": -4,
    "lead": "Arjun Rao",
    "status": "DONE"
   }
  ],
  "payments": [
   {
    "amount": 18000,
    "status": "RECEIVED",
    "note": "Yearly membership",
    "customer": "Arjun Rao",
    "method": "UPI",
    "paidDaysAgo": 15
   },
   {
    "amount": 2000,
    "status": "RECEIVED",
    "note": "Monthly fee",
    "customer": "Priyanka Shah",
    "method": "CASH",
    "paidDaysAgo": 3
   },
   {
    "amount": 15000,
    "status": "PENDING",
    "note": "Yearly membership offer",
    "lead": "Vishal Pawar",
    "dueInDays": 5
   }
  ]
 }
}
$j$::jsonb
WHERE code = 'gym';

UPDATE blueprint SET definition = definition ||
$j$
{
 "sample": {
  "customers": [
   {
    "name": "Aditya Kulkarni",
    "custom": {
     "guardian_name": "Mr. Kulkarni"
    },
    "email": "aditya@example.com",
    "phone": "9876504001",
    "source": "Walk-in",
    "daysAgo": 20
   },
   {
    "name": "Ritika Sen",
    "custom": {
     "guardian_name": "Mrs. Sen"
    },
    "email": "ritika@example.com",
    "phone": "9876504002",
    "source": "Referral",
    "daysAgo": 12
   },
   {
    "name": "Yash Malhotra",
    "custom": {
     "guardian_name": "Mr. Malhotra"
    },
    "email": "yash@example.com",
    "phone": "9876504003",
    "source": "Website",
    "daysAgo": 6
   }
  ],
  "leads": [
   {
    "name": "Ananya Bose",
    "stage": "Enquiry",
    "daysAgo": 1,
    "custom": {
     "course_interest": "Data Science",
     "preferred_batch": "Weekend"
    },
    "source": "Website",
    "phone": "9876504010"
   },
   {
    "name": "Rohit Sharma",
    "stage": "Counselling",
    "daysAgo": 4,
    "custom": {
     "course_interest": "Web Development",
     "preferred_batch": "Evening"
    },
    "source": "Walk-in",
    "touchedDaysAgo": 1,
    "note": "Working during the day, wants an evening batch.",
    "phone": "9876504011"
   },
   {
    "name": "Tanvi Joshi",
    "stage": "Application",
    "daysAgo": 8,
    "custom": {
     "course_interest": "Data Science",
     "preferred_batch": "Morning"
    },
    "source": "Referral",
    "touchedDaysAgo": 5,
    "phone": "9876504012"
   },
   {
    "name": "Aditya Kulkarni",
    "stage": "Admitted",
    "daysAgo": 20,
    "custom": {
     "course_interest": "Java Full Stack",
     "preferred_batch": "Morning"
    },
    "source": "Walk-in",
    "touchedDaysAgo": 8,
    "customer": "Aditya Kulkarni",
    "phone": "9876504001"
   },
   {
    "name": "Ritika Sen",
    "stage": "Admitted",
    "daysAgo": 12,
    "custom": {
     "course_interest": "UI/UX Design",
     "preferred_batch": "Evening"
    },
    "source": "Referral",
    "touchedDaysAgo": 6,
    "customer": "Ritika Sen",
    "phone": "9876504002"
   },
   {
    "name": "Sahil Khan",
    "stage": "Lost",
    "daysAgo": 25,
    "custom": {
     "course_interest": "Digital Marketing"
    },
    "source": "Website",
    "touchedDaysAgo": 18,
    "phone": "9876504013"
   }
  ],
  "tasks": [
   {
    "title": "Call Ananya Bose and schedule counselling",
    "dueInDays": 0,
    "lead": "Ananya Bose",
    "status": "OPEN"
   },
   {
    "title": "Send the course brochure to Rohit Sharma",
    "dueInDays": 1,
    "lead": "Rohit Sharma",
    "status": "OPEN"
   },
   {
    "title": "Collect application documents from Tanvi Joshi",
    "dueInDays": -1,
    "lead": "Tanvi Joshi",
    "status": "OPEN"
   },
   {
    "title": "Admission paperwork for Aditya Kulkarni",
    "dueInDays": -6,
    "lead": "Aditya Kulkarni",
    "status": "DONE"
   }
  ],
  "payments": [
   {
    "amount": 25000,
    "status": "RECEIVED",
    "note": "Admission fee",
    "customer": "Aditya Kulkarni",
    "method": "UPI",
    "paidDaysAgo": 8
   },
   {
    "amount": 45000,
    "status": "PENDING",
    "note": "First term fee",
    "customer": "Aditya Kulkarni",
    "dueInDays": 14
   },
   {
    "amount": 25000,
    "status": "RECEIVED",
    "note": "Admission fee",
    "customer": "Ritika Sen",
    "method": "CARD",
    "paidDaysAgo": 6
   }
  ]
 }
}
$j$::jsonb
WHERE code = 'education';