package kbee.pjsf.io;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;

import org.hibernate.SessionFactory;

import com.novamens.beans.BeansService;
import com.novamens.content.dao.ContentDao;
import com.novamens.content.model.Classificable;
import com.novamens.content.model.DataSet;
import com.novamens.content.model.DataSetMember;
import com.novamens.kbee.content.command.AsyncCommand;
import com.novamens.kbee.content.script.KbeeClassificableScriptWrapper;
import com.novamens.service.SecurityService;
import com.novamens.service.ServiceLocator;
import com.novamens.transaction.Transaction;

import kbee.util.PropertiesFactory;


public class JuecesUpdate extends AsyncCommand {

//    private static final Logger logger =
//            LoggerFactory.getLogger(JuecesUpdate.class);

	private String logsPath;
	
    public JuecesUpdate() {
		setName("Update Jueces PJSF");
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
	
     		transaction = beginTransaction();
     		
			DataSet dataset = getDataSet("juez");
			for (DataSetMember member :  getContentDao().getMembers(dataset, "strvalue")) {
//				String fullName = member.getStrValue();
//				int index = fullName.indexOf(",");
//				if (index>0) {
//					String lastName = fullName.substring(index+1).trim(); 
//					String firstName = fullName.substring(0,index);
//					firstName = firstName.replace(".", "");
//					firstName = firstName.trim();
//					set(member, "nombre", firstName);
//					set(member, "apellido", lastName);
//					String dn = lastName;
//					if (firstName!=null && !"".equals(firstName.trim()))
//					dn += ", "+firstName;
//					member.setStrValue(dn);
//					getContentDao().save(member);
//				}
				String lastName = (String)get(member, "apellido"); 
				String firstName = (String)get(member, "nombre"); 
				String dn = lastName;
				if (firstName!=null && !"".equals(firstName.trim()))
				dn += ", "+firstName;
				member.setStrValue(dn);
				getContentDao().save(member);
			}
			
			transaction.commit();
	        
	        end();
    	}
		catch (Exception e) {
			transaction.rollback();
			e.printStackTrace();
			getLogger().error(e);
			getLogger().info("END CON " + e.getMessage());
			stop();
		}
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
	
	private Object get(Classificable content, String attribute) {
		Object value = (new KbeeClassificableScriptWrapper(content)).getValue(attribute);
		if (value instanceof KbeeClassificableScriptWrapper) {
			value = ((KbeeClassificableScriptWrapper)value).getObject();
		}
		return value;
	}
	
	private String getLoggerName(String lote) {
		String name = logsPath +"/importacion-" + lote.toLowerCase() + "-";
		DateFormat format = new SimpleDateFormat("MM-dd-yyyy");
		name += format.format(new Date());
		name += "-" + String.valueOf(getId()) + ".log";
		return name;
	}
	
	private SessionFactory getSessionFactory() {
		return (SessionFactory)ServiceLocator.getService(BeansService.class).getBean("sessionFactory");
	}
    
	private ContentDao getContentDao() {
		return (ContentDao)ServiceLocator.getService(BeansService.class).getBean("contentDao");
	}
}