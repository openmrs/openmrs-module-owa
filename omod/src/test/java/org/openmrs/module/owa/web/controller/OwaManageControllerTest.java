package org.openmrs.module.owa.web.controller;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.openmrs.GlobalProperty;
import org.openmrs.api.context.Context;
import org.openmrs.module.ModuleConstants;
import org.openmrs.module.owa.AppManager;
import org.openmrs.web.WebConstants;
import org.openmrs.web.test.BaseModuleWebContextSensitiveTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.ui.ModelMap;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.io.File;
import java.nio.file.Files;
import java.util.Properties;

public class OwaManageControllerTest extends BaseModuleWebContextSensitiveTest {
	
	private static final String APP_NAME = "Polymer designer";
	
	Properties originalRuntimeProperties;
	
	AppManager appManager;
	
	@Before
	public void setUp() throws Exception {
		originalRuntimeProperties = Context.getRuntimeProperties();
		File owaDir = Files.createTempDirectory("owa").toFile();
		Context.getAdministrationService().saveGlobalProperty(
		    new GlobalProperty(AppManager.KEY_APP_FOLDER_PATH, owaDir.getPath()));
		appManager = applicationContext.getBean(AppManager.class);
		appManager.installApp(new File("src/test/resources/designer.zip"), "designer.zip", "http://localhost:8080");
	}
	
	@After
	public void restoreRuntimeProperties() {
		Context.setRuntimeProperties(originalRuntimeProperties);
	}
	
	private void setAllowWebAdmin(boolean allow) {
		Properties props = Context.getRuntimeProperties();
		props.setProperty(ModuleConstants.RUNTIMEPROPERTY_ALLOW_ADMIN, String.valueOf(allow));
		Context.setRuntimeProperties(props);
	}
	
	private OwaManageController getController() {
		return applicationContext.getBean(OwaManageController.class);
	}
	
	@Test
	public void deleteApp_shouldNotDeleteWhenWebAdminIsDisabled() {
		setAllowWebAdmin(false);
		MockHttpSession session = new MockHttpSession();
		
		getController().deleteApp(APP_NAME, new ModelMap(), session);
		
		Assert.assertTrue(appManager.exists(APP_NAME));
		Assert.assertEquals(Context.getMessageSourceService().getMessage("owa.delete_not_allowed"),
		    session.getAttribute(WebConstants.OPENMRS_ERROR_ATTR));
	}
	
	@Test
	public void deleteApp_shouldDeleteWhenWebAdminIsEnabled() {
		setAllowWebAdmin(true);
		
		getController().deleteApp(APP_NAME, new ModelMap(), new MockHttpSession());
		
		Assert.assertFalse(appManager.exists(APP_NAME));
	}
	
	@Test
	public void deleteApp_shouldIgnoreReturnUrl() throws Exception {
		setAllowWebAdmin(true);
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/module/owa/deleteApp.htm");
		request.setParameter("appName", APP_NAME);
		request.setParameter("returnURL", "redirect:https://example.org");
		
		HandlerExecutionChain chain = null;
		for (RequestMappingHandlerMapping mapping : applicationContext.getBeansOfType(RequestMappingHandlerMapping.class)
		        .values()) {
			chain = chain != null ? chain : mapping.getHandler(request);
		}
		RequestMappingHandlerAdapter adapter = applicationContext.getBeansOfType(RequestMappingHandlerAdapter.class)
		        .values().iterator().next();
		ModelAndView mav = adapter.handle(request, new MockHttpServletResponse(), chain.getHandler());
		
		Assert.assertEquals("redirect:manage.form", mav.getViewName());
	}
}
