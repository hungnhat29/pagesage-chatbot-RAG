package vn.ontap.ingest;

/** Lý do job đang chờ (R-24-8). */
public enum WaitReason { RATE_LIMIT, OVERLOADED, DAILY_QUOTA }
