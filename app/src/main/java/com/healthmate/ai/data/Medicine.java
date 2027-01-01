package com.healthmate.ai.data;

public class Medicine {
    public long id;
    public String name = "";
    public String dose = "";
    /** Списък часове "HH:mm", разделени със запетая. */
    public String times = "";
    /** Дни от седмицата: 1=понеделник ... 7=неделя, разделени със запетая. */
    public String days = "1,2,3,4,5,6,7";
    public String notes = "";
    public boolean active = true;
    public long created = System.currentTimeMillis();
}
