package com.novamens.kbee.interceptor;

import org.hibernate.collection.spi.PersistentCollection;
import org.hibernate.event.spi.PostCollectionUpdateEvent;
import org.hibernate.event.spi.PostCollectionUpdateEventListener;
import org.hibernate.event.spi.PreCollectionUpdateEvent;
import org.hibernate.event.spi.PreCollectionUpdateEventListener;
import org.hibernate.persister.collection.CollectionPersister;

import com.novamens.event.AppDeleteEvent;
import com.novamens.event.EventService;
import com.novamens.hibernate.event.HibernateHierarchyEvent;
import com.novamens.kbee.content.model.KbeeDataSetMember;
import com.novamens.service.ServiceLocator;

public class CollectionEventListener implements PreCollectionUpdateEventListener {
	private static final long serialVersionUID = -1L;

	@Override
	public void onPreUpdateCollection(PreCollectionUpdateEvent event) {

	    PersistentCollection collection = event.getCollection();

	    String role = collection.getRole();

	    if (!(KbeeDataSetMember.class.getName() + ".classifications")
	            .equals(role)) {
	        return;
	    }

	    CollectionPersister persister = event.getSession()
	            .getFactory()
	            .getMetamodel()
	            .collectionPersister(role);

	    // ¿Cambió el contenido respecto del snapshot?
	    boolean changed = !collection.equalsSnapshot(persister);

	    if (!changed) {
	        return;
	    }

	    Object owner = event.getAffectedOwnerOrNull();

	    if (owner instanceof KbeeDataSetMember) {

	        KbeeDataSetMember member = (KbeeDataSetMember) owner;

	        if (member.getDataSet().isHierachical()) {
	    		ServiceLocator
	    			.getService(EventService.class)
	    			.fire(new HibernateHierarchyEvent(member));

	            // Hubo una modificación efectiva en classifications
	        }
	    }
	}
}
