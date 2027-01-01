package com.healthmate.ai.data;

public class Intake {
    public long id;
    public long medId;
    public String medName = "";
    /** "taken" или "skipped". */
    public String status = "";
    public long scheduled;
    public long ts;
}
