package com.dundermufflin.backend.monitoring;

import com.dundermufflin.backend.dto.AnalyticsDtos.OperationalAlert;
import com.dundermufflin.backend.monitoring.MonitoringDtos.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.*;
import java.util.*;

@Repository
public class MonitoringStore {
    private final JdbcTemplate jdbc;
    public MonitoringStore(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    // Shared transaction lock across all backend instances; held until commit/rollback.
    boolean lock() { return Boolean.TRUE.equals(jdbc.queryForObject("SELECT pg_try_advisory_xact_lock(4200401)",Boolean.class)); }
    private static Instant instant(ResultSet r,String col) throws SQLException {
        var t=r.getObject(col,OffsetDateTime.class); return t==null?null:t.toInstant();
    }
    private static OffsetDateTime ts(Instant i) {return i.atOffset(ZoneOffset.UTC);}
    private static final RowMapper<Run> RUN=(r,n)->new Run(r.getLong("id"),r.getString("trigger_type"),instant(r,"started_at"),instant(r,"finished_at"),r.getString("status"),r.getInt("products_checked"),r.getInt("active_alerts"),r.getInt("pending_recommendations"),r.getString("error"));
    private static final RowMapper<Alert> ALERT=(r,n)->new Alert(r.getLong("id"),r.getString("alert_key"),r.getString("type"),r.getString("severity"),r.getString("entity_type"),r.getLong("entity_id"),r.getString("reference"),r.getString("message"),r.getString("status"),instant(r,"first_seen_at"),instant(r,"last_seen_at"),instant(r,"resolved_at"));
    private static final RowMapper<Recommendation> REC=(r,n)->new Recommendation(r.getLong("id"),r.getLong("product_id"),r.getString("product_name"),r.getObject("supplier_id",Long.class),r.getString("supplier_name"),r.getInt("quantity"),r.getObject("deadline_days",Integer.class),r.getObject("estimated_delivery_days",Integer.class),r.getString("risk"),r.getString("warning"),r.getString("status"),instant(r,"created_at"),instant(r,"updated_at"),r.getObject("purchase_order_id",Long.class),instant(r,"approved_at"));
    public List<Run> history(int limit) {return jdbc.query("SELECT * FROM monitoring_runs ORDER BY id DESC LIMIT ?",RUN,limit);}
    public List<Alert> alerts(String status, int limit) {return jdbc.query("SELECT * FROM inventory_alerts WHERE (? = 'ALL' OR status=?) ORDER BY CASE severity WHEN 'CRITICAL' THEN 0 WHEN 'HIGH' THEN 1 ELSE 2 END, last_seen_at DESC,id DESC LIMIT ?",ALERT,status,status,limit);}
    public List<Recommendation> recommendations(String status,int limit) {return jdbc.query("SELECT * FROM restock_recommendations WHERE (? = 'ALL' OR status=?) ORDER BY CASE risk WHEN 'CRITICAL' THEN 0 ELSE 1 END,updated_at DESC,id DESC LIMIT ?",REC,status,status,limit);}
    Optional<Recommendation> recommendation(long id) {return jdbc.query("SELECT * FROM restock_recommendations WHERE id=?",REC,id).stream().findFirst();}
    List<Alert> openAlerts() {return jdbc.query("SELECT * FROM inventory_alerts WHERE status='OPEN'",ALERT);}
    List<Recommendation> pending() {return jdbc.query("SELECT * FROM restock_recommendations WHERE status='PENDING'",REC);}
    int countAlerts(){return jdbc.queryForObject("SELECT count(*) FROM inventory_alerts WHERE status='OPEN'",Integer.class);}
    int countPending(){return jdbc.queryForObject("SELECT count(*) FROM restock_recommendations WHERE status='PENDING'",Integer.class);}
    Run record(String trigger,Instant start,String status,int products,int alerts,int recommendations,String error) {
        return jdbc.queryForObject("""
            INSERT INTO monitoring_runs(trigger_type,started_at,finished_at,status,products_checked,active_alerts,pending_recommendations,error)
            VALUES (?,?,?,?,?,?,?,?) RETURNING *
            """,RUN,trigger,ts(start),ts(Instant.now()),status,products,alerts,recommendations,error);
    }
    void upsertAlert(OperationalAlert a, Instant now) {
        jdbc.update("""
            INSERT INTO inventory_alerts(alert_key,type,severity,entity_type,entity_id,reference,message,status,first_seen_at,last_seen_at)
            VALUES (?,?,?,?,?,?,?,'OPEN',?,?)
            ON CONFLICT (alert_key) WHERE status='OPEN' DO UPDATE SET
            severity=excluded.severity, reference=excluded.reference,message=excluded.message,last_seen_at=excluded.last_seen_at
            """,a.id(),a.type().name(),a.severity().name(),a.entityType(),a.entityId(),a.reference(),a.message(),ts(now),ts(now));
    }
    void resolve(long id,Instant now) {jdbc.update("UPDATE inventory_alerts SET status='RESOLVED', resolved_at=? WHERE id=?",ts(now),id);}
    void upsertRecommendation(long productId,String productName,Long supplierId,String supplierName,
                              int quantity,Integer deadline,Integer eta,String risk,String warning,Instant now) {
        jdbc.update("""
            INSERT INTO restock_recommendations(product_id,product_name,supplier_id,supplier_name,quantity,deadline_days,estimated_delivery_days,risk,warning,status,created_at,updated_at)
            VALUES (?,?,?,?,?,?,?,?,?,'PENDING',?,?)
            ON CONFLICT (product_id) WHERE status='PENDING' DO UPDATE SET product_name=excluded.product_name,
            supplier_id=excluded.supplier_id,supplier_name=excluded.supplier_name,quantity=excluded.quantity,
            deadline_days=excluded.deadline_days,estimated_delivery_days=excluded.estimated_delivery_days,risk=excluded.risk,
            warning=excluded.warning,updated_at=excluded.updated_at
            """,productId,productName,supplierId,supplierName,quantity,deadline,eta,risk,warning,ts(now),ts(now));
    }
    void supersede(long id,Instant now){jdbc.update("UPDATE restock_recommendations SET status='SUPERSEDED',updated_at=? WHERE id=?",ts(now),id);}
    Recommendation approve(long id,long purchaseOrderId,Instant now){
        return jdbc.queryForObject("UPDATE restock_recommendations SET status='APPROVED',purchase_order_id=?,approved_at=?,updated_at=? WHERE id=? RETURNING *",REC,purchaseOrderId,ts(now),ts(now),id);
    }
}
