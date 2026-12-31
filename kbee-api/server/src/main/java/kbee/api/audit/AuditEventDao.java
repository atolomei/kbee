package kbee.api.audit;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.hibernate.SessionFactory;
import org.hibernate.query.Query;

import com.novamens.beans.BeansService;
import com.novamens.security.User;
import com.novamens.service.ServiceLocator;
import com.novamens.transaction.Transaction;
import com.novamens.transaction.TransactionService;

import kbee.api.model.ApiEventType;

public class AuditEventDao {

    public void save(AuditEvent event) {

        Transaction transaction = null;

        try {
            transaction = beginTransaction();

            getSessionFactory()
                    .getCurrentSession()
                    .save(event);

            transaction.commit();

        } catch (RuntimeException e) {

            if (transaction != null) {
                transaction.rollback();
            }

            throw e;
        }
    }

    public List<AuditEvent> search(
            ApiEventType type,
            User user,
            OffsetDateTime fromDate,
            OffsetDateTime toDate,
            Map<String, String> payloadFilters,
            int offset,
            int limit) {

        Map<String, Object> parameters = new LinkedHashMap<>();

        String hql = "select e from AuditEvent e"
                + buildWhere(
                        type,
                        user,
                        fromDate,
                        toDate,
                        payloadFilters,
                        parameters)
                + " order by e.time desc, e.eventId desc";

        Query<AuditEvent> query = getSessionFactory()
                .getCurrentSession()
                .createQuery(hql, AuditEvent.class);

        parameters.forEach(query::setParameter);

        return query
                .setFirstResult(offset)
                .setMaxResults(limit)
                .list();
    }

    public long count(
            ApiEventType type,
            User user,
            OffsetDateTime fromDate,
            OffsetDateTime toDate,
            Map<String, String> payloadFilters) {

        Map<String, Object> parameters = new LinkedHashMap<>();

        String hql = "select count(e) from AuditEvent e"
                + buildWhere(
                        type,
                        user,
                        fromDate,
                        toDate,
                        payloadFilters,
                        parameters);

        Query<Long> query = getSessionFactory()
                .getCurrentSession()
                .createQuery(hql, Long.class);

        parameters.forEach(query::setParameter);

        return query.uniqueResult();
    }
    
    public AuditEvent get(UUID eventId) {

        return getSessionFactory()
                .getCurrentSession()
                .get(AuditEvent.class, eventId);
    }

    private String buildWhere(
            ApiEventType type,
            User user,
            OffsetDateTime fromDate,
            OffsetDateTime toDate,
            Map<String, String> payloadFilters,
            Map<String, Object> parameters) {

        StringBuilder hql = new StringBuilder(" where 1 = 1");

        if (type != null) {
            hql.append(" and e.type = :type");
            parameters.put("type", type);
        }

        if (user != null) {
            hql.append(" and e.user = :user");
            parameters.put("user", user);
        }

        if (fromDate != null) {
            hql.append(" and e.time >= :fromDate");
            parameters.put("fromDate", fromDate);
        }

        if (toDate != null) {
            hql.append(" and e.time < :toDate");
            parameters.put("toDate", toDate);
        }

        if (payloadFilters != null) {

            int index = 0;

            for (Map.Entry<String, String> filter : payloadFilters.entrySet()) {

                String key = "payloadKey" + index;
                String value = "payloadValue" + index;

                hql.append(
                        " and function('jsonb_extract_path_text', e.payload, :"
                ).append(key)
                 .append(") = :")
                 .append(value);

                parameters.put(key, filter.getKey());
                parameters.put(value, filter.getValue());

                index++;
            }
        }

        return hql.toString();
    }

    private SessionFactory getSessionFactory() {

        return (SessionFactory) ServiceLocator
                .getService(BeansService.class)
                .getBean("sessionFactory");
    }

    protected Transaction beginTransaction() {

        return ServiceLocator
                .getService(TransactionService.class)
                .beginTransaction(true);
    }
}
