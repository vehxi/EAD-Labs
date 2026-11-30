package ru.kafpin.kafedraais.models;

import java.sql.Timestamp;

public class AuditLog {
    private int logId;
    private String tableName;
    private String operation;
    private int recordId;
    private Timestamp logTime;
    private String changedBy;

    public AuditLog(int logId, String tableName, String operation, int recordId, Timestamp logTime, String changedBy) {
        this.logId = logId;
        this.tableName = tableName;
        this.operation = operation;
        this.recordId = recordId;
        this.logTime = logTime;
        this.changedBy = changedBy;
    }

    public int getLogId() { return logId; }
    public String getTableName() { return tableName; }
    public String getOperation() { return operation; }
    public int getRecordId() { return recordId; }
    public Timestamp getLogTime() { return logTime; }
    public String getChangedBy() { return changedBy; }
}
