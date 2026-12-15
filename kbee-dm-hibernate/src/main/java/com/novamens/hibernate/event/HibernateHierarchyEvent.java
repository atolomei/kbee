package com.novamens.hibernate.event;

import com.novamens.event.AppUpdateEvent;

public class HibernateHierarchyEvent extends AppUpdateEvent {
	
	public HibernateHierarchyEvent(Object object) {
		super(object);
	}
	
}
