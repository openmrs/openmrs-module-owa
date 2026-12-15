package org.openmrs.module.owa.web.controller;

import org.junit.Test;
import org.openmrs.GlobalProperty;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.context.Context;
import org.openmrs.module.owa.AppManager;
import org.openmrs.web.test.BaseModuleWebContextSensitiveTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.context.request.ServletWebRequest;

import java.util.Collections;

public class SettingsFormControllerTest extends BaseModuleWebContextSensitiveTest {
	
	@Test(expected = APIAuthenticationException.class)
	public void handleSubmission_shouldRequireManageGlobalPropertiesPrivilege() {
		SettingsFormController controller = applicationContext.getBean(SettingsFormController.class);
		SettingsFormController.GlobalPropertiesModel model = controller.new GlobalPropertiesModel(
		        Collections.singletonList(new GlobalProperty(AppManager.KEY_APP_FOLDER_PATH, "/tmp/elsewhere")));
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/module/owa/settings.form");
		Context.logout();
		Context.addProxyPrivilege("Manage OWA");
		
		controller.handleSubmission(model, new BeanPropertyBindingResult(model, "globalPropertiesModel"),
		    new ServletWebRequest(request), request);
	}
}
