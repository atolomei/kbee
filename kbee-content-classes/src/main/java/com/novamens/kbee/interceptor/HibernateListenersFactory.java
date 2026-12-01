package com.novamens.kbee.interceptor;

import org.hibernate.SessionFactory;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.event.service.spi.EventListenerRegistry;
import org.hibernate.event.spi.EventType;

public class HibernateListenersFactory {

    private SessionFactory sessionFactory;

    public void init() {

        SessionFactoryImplementor factory =
                sessionFactory.unwrap(SessionFactoryImplementor.class);

        EventListenerRegistry registry = factory
                .getServiceRegistry()
                .getService(EventListenerRegistry.class);

        registry.appendListeners(
        	    EventType.PRE_COLLECTION_UPDATE,
                new CollectionEventListener()
        );
    }

    public void setSessionFactory(SessionFactory sessionFactory) {
        this.sessionFactory = sessionFactory;
    }
}