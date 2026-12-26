package kbee.pjsf.io;

import java.io.IOException;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.hibernate.SessionFactory;
import org.slf4j.LoggerFactory;
import org.slf4j.Logger;

import com.novamens.beans.BeansService;
import com.novamens.content.base.Content;
import com.novamens.content.dao.ContentDao;
import com.novamens.content.model.Classificable;
import com.novamens.content.model.DataSet;
import com.novamens.content.model.DataSetMember;
import com.novamens.indexer.java.JavaIndexerService;
import com.novamens.indexer.query.ResultSet;
import com.novamens.indexer.service.Index;
import com.novamens.kbee.content.base.KbeeContent;
import com.novamens.kbee.content.command.AsyncCommand;
import com.novamens.kbee.content.document.KbeeIDoc;
import com.novamens.kbee.content.script.KbeeClassificableScriptWrapper;
import com.novamens.service.SecurityService;
import com.novamens.service.ServiceLocator;
import com.novamens.transaction.Transaction;

import kbee.pjsf.rag.RagClient;
import kbee.rag.api.model.VoicePath;
import kbee.rag.api.response.DocumentVoicesResponse;
import kbee.util.PropertiesFactory;


public class VocesUpdate extends AsyncCommand {

    private static final Logger logger =
            LoggerFactory.getLogger(VocesUpdate.class);

	private String logsPath;
	private ResultSet fallosSet;
    private RagClient ragService;
    private int i = 0;
    private ThesaurusService thesaurusService;
    

	
    public VocesUpdate() {
		setName("Update Voces PJSF");
    }

    @Override
	public void executeAsync() {
 		Transaction transaction = null;
    	try {
    		
			
    		logsPath = PropertiesFactory
	 				.getInstance("kbee")
	 				.getProperties()
	 				.getProperty("pjsf.logs", "logs").trim();
    		
			setLogger(getLoggerName("1"));
			com.novamens.hibernate.session.Session.setApi(true);
			com.novamens.hibernate.session.Session.open();
			ServiceLocator.getService(SecurityService.class).authenticate("root@pjsf");
			
			thesaurusService = new ThesaurusService(getDataSet("tesauro"));
			
			ragService = new RagClient(
					"http://localhost:8081/",
					"admin",
					"kbeerag");
			
			while (getFallos().hasNext()) {
				KbeeIDoc fallo = (KbeeIDoc)getFallos().next().getObject();
				update(fallo);
				i++;
			}	
	        
	        end();
    	}
		catch (Exception e) {
			e.printStackTrace();
			getLogger().error(e);
			getLogger().info("END CON " + e.getMessage());
			stop();
		}
    }
    
    
	
	@Override
	public double getProgress() {
		return (double) i/(double) getTotalItems() * 100;
	}

	@Override
	public long getTotalItems() {
		return getFallos().size();
		
	}
	
	@Override
	public long getTotalItemsProcessed() {
		return i;
	}
    
    
    
    private void update(KbeeIDoc fallo) {
    	
    	if (Integer.valueOf(fallo.getExternalId())<53000) {
    		System.out.println(fallo.getExternalId());
    		return;
    	}
    	
    	if (getList(fallo, "voz")!=null && !getList(fallo, "voz").isEmpty()) {
    		return;
    	}
    	
    	Transaction transaction = null;
    	try {
    		transaction = beginTransaction();
			com.novamens.hibernate.session.Session.setApi(true);
			
			List<DataSetMember>voces =  getVoces(fallo.getExternalId());
			set(fallo, "voz", voces);
			
			transaction.commit();
		}
		catch (Exception e) {
			e.printStackTrace();
			getLogger().error(e);
			transaction.rollback();
		}
    }


	private ResultSet getFallos() {
		if (fallosSet==null) {
			ServiceLocator.getService(SecurityService.class).authenticate("root@pjsf");
			FallosQuery query = new FallosQuery(getQueryIndex());
			fallosSet = query.execute();
		}	
		return fallosSet;
	}	

	
	private List<DataSetMember> getVoces(String id) throws IOException, InterruptedException {
		List<DataSetMember> members = new ArrayList<>();
		if (Integer.valueOf(id)<53000) {
			return members;
		}
		List<VoicePath> voces = ragService.getVoices("fallo-"+id);
		for (VoicePath path : voces) {
			DataSetMember member = thesaurusService.createVoz(path);
			members.add(member);
		}
		return members;
	}
    
	private DataSet getDataSet(String name) {
		for (DataSet dataset : getContentDao().getDataSets(getDomain())) {
			if (name.toLowerCase().equals(dataset.getAlias().toLowerCase()) || name.equals(dataset.getName())) {
				return dataset;
			}
		}
		return null;
	}
	
	private void set(Classificable content, String attribute, Object value) {
		(new KbeeClassificableScriptWrapper(content)).setValue(attribute, value);
	}
	
	private String getLoggerName(String lote) {
		String name = logsPath +"/importacion-" + lote.toLowerCase() + "-";
		DateFormat format = new SimpleDateFormat("MM-dd-yyyy");
		name += format.format(new Date());
		name += "-" + String.valueOf(getId()) + ".log";
		return name;
	}
	
	private List<?> getList(KbeeContent content, String attribute) {
		return (new KbeeClassificableScriptWrapper(content)).getValues(attribute);
	}
	
	protected Index getQueryIndex() {
		return getDomain().getService(JavaIndexerService.class).getIndex();
	}
	
	private SessionFactory getSessionFactory() {
		return (SessionFactory)ServiceLocator.getService(BeansService.class).getBean("sessionFactory");
	}
    
	private ContentDao getContentDao() {
		return (ContentDao)ServiceLocator.getService(BeansService.class).getBean("contentDao");
	}
}