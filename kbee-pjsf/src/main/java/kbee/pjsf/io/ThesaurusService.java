package kbee.pjsf.io;

import java.util.List;

import com.novamens.beans.BeansService;
import com.novamens.content.dao.ContentDao;
import com.novamens.content.model.Classificable;
import com.novamens.content.model.DataSet;
import com.novamens.content.model.DataSetMember;
import com.novamens.kbee.content.model.KbeeDataSetMember;
import com.novamens.kbee.content.script.KbeeClassificableScriptWrapper;
import com.novamens.service.ServiceLocator;

import kbee.rag.api.model.VoicePath;

public class ThesaurusService {

	private DataSet thesaurus;

	public ThesaurusService(DataSet thesaurus) {
		this.thesaurus = thesaurus;
			
	}
		
	public DataSetMember createVoz(VoicePath path) {
			DataSetMember vozmember = null;
			DataSetMember broadermember = null;
			for (kbee.rag.api.model.VoiceNode voz : path.path()) {
				vozmember = getContentDao().findMemberByExternalId(voz.id());
				if (vozmember==null) {
					DataSet thesaurus =
					        (DataSet) getContentDao().reload(this.thesaurus);
					vozmember= thesaurus.createMember();
					vozmember.setExternalId(voz.id());
					vozmember.setStrValue(voz.preferredLabel());
					if (broadermember!=null) {
						List<DataSetMember> parents = List.of(broadermember);
						((KbeeDataSetMember)vozmember).setParents(parents);
						set(vozmember, "general", broadermember);
					}
					broadermember = vozmember;
					getContentDao().save(vozmember);
					getContentDao().flush();
					vozmember = (DataSetMember)getContentDao().reload(vozmember);
				}
				else {
					broadermember = vozmember;
				}
			}
			return vozmember;
		}
	
	private void set(Classificable content, String attribute, Object value) {
		(new KbeeClassificableScriptWrapper(content)).setValue(attribute, value);
	}
		
	private ContentDao getContentDao() {
		return (ContentDao)ServiceLocator.getService(BeansService.class).getBean("contentDao");
	}
		
}
