package org.openmrs.module.owa.web.controller;

import org.apache.commons.io.FileUtils;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;
import org.openmrs.GlobalProperty;
import org.openmrs.api.context.Context;
import org.openmrs.api.context.ServiceContext;
import org.openmrs.messagesource.MessageSourceService;
import org.openmrs.module.ModuleConstants;
import org.openmrs.module.owa.AppManager;
import org.openmrs.util.OpenmrsClassLoader;
import org.openmrs.web.WebConstants;
import org.openmrs.web.test.BaseModuleWebContextSensitiveTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockServletContext;

import javax.servlet.http.HttpServletRequest;
import java.io.File;
import java.io.FileInputStream;
import java.nio.file.Files;
import java.util.Properties;
import java.util.zip.ZipFile;
import java.net.URL;

/**
 * @author sunbiz
 */
public class AddAppControllerTest extends BaseModuleWebContextSensitiveTest {
	
	MessageSourceService originalMessageSourceService;
	
	MessageSourceService messageSourceService;
	
	Properties originalRuntimeProperties;
	
	public AddAppControllerTest() {
		
	}
	
	@Before
	public void setUpMockMessageSourceService() {
		originalMessageSourceService = ServiceContext.getInstance().getMessageSourceService();
		messageSourceService = Mockito.mock(MessageSourceService.class);
		
		Context.getAdministrationService().saveGlobalProperty(new GlobalProperty(AppManager.KEY_APP_FOLDER_PATH, "owa"));
	}
	
	@Before
	public void allowWebAdmin() {
		originalRuntimeProperties = Context.getRuntimeProperties();
		setAllowWebAdmin(true);
	}
	
	@After
	public void restoreOriginalMessageSourceService() {
		if (originalMessageSourceService != null) {
			ServiceContext.getInstance().setMessageSourceService(originalMessageSourceService);
		}
	}
	
	@After
	public void restoreRuntimeProperties() {
		Context.setRuntimeProperties(originalRuntimeProperties);
	}
	
	/** Points the app folder at a new empty temp directory, so files left by earlier runs can't affect a test. */
	private File useTempAppFolder() throws Exception {
		File owaDir = Files.createTempDirectory("owa").toFile();
		Context.getAdministrationService().saveGlobalProperty(
		    new GlobalProperty(AppManager.KEY_APP_FOLDER_PATH, owaDir.getPath()));
		return owaDir;
	}
	
	private void setAllowWebAdmin(boolean allow) {
		Properties props = Context.getRuntimeProperties();
		props.setProperty(ModuleConstants.RUNTIMEPROPERTY_ALLOW_ADMIN, String.valueOf(allow));
		Context.setRuntimeProperties(props);
	}
	
	private AddAppController getController() {
		return (AddAppController) applicationContext.getBean("addAppController");
	}
	
	private MockMultipartFile designerZip(String originalFilename) throws Exception {
		return new MockMultipartFile("file", originalFilename, "application/zip",
		        new FileInputStream(new File("src/test/resources/designer.zip")));
	}
	
	@Test
	public void upload_shouldRejectWithErrorWhenWebAdminIsDisabled() throws Exception {
		setAllowWebAdmin(false);
		HttpServletRequest request = new MockHttpServletRequest("POST", "/module/owa/addApp.htm");
		
		File owaDir = useTempAppFolder();
		
		String view = getController().upload(designerZip("owa-forbidden-form-upload.zip"), request);
		
		Assert.assertEquals("redirect:manage.form", view);
		Assert.assertEquals(Context.getMessageSourceService().getMessage("owa.upload_not_allowed"),
		    request.getSession().getAttribute(WebConstants.OPENMRS_ERROR_ATTR));
		Assert.assertArrayEquals(new String[0], owaDir.list());
	}
	
	@Test
	public void upload_shouldRejectFileNameWithDirectory() throws Exception {
		File inParent = new File(new File("").getAbsoluteFile().getParentFile(), "owa-other-dir-form-test.zip");
		File appInParent = new File(new File(applicationContext.getBean(AppManager.class).getAppFolderPath())
		        .getAbsoluteFile().getParentFile(), "owa-other-dir-form-test");
		HttpServletRequest request = new MockHttpServletRequest("POST", "/module/owa/addApp.htm");
		try {
			String view = getController().upload(designerZip("../owa-other-dir-form-test.zip"), request);
			
			Assert.assertEquals("redirect:manage.form", view);
			Assert.assertEquals(Context.getMessageSourceService().getMessage("owa.invalid_file_name"),
			    request.getSession().getAttribute(WebConstants.OPENMRS_ERROR_ATTR));
			Assert.assertFalse(inParent.exists());
			Assert.assertFalse(appInParent.exists());
		}
		finally {
			inParent.delete();
			FileUtils.deleteQuietly(appInParent);
		}
	}
	
	@Test
	public void upload_shouldNotLeaveUploadInWorkingDirectory() throws Exception {
		File leftover = new File("owa-form-upload-test.zip");
		HttpServletRequest request = new MockHttpServletRequest("POST", "/module/owa/addApp.htm");
		try {
			getController().upload(designerZip("owa-form-upload-test.zip"), request);
			
			Assert.assertFalse(leftover.exists());
		}
		finally {
			leftover.delete();
		}
	}
	
	/**
	 * Test of upload method, of class AddAppController.
	 */
	@Test
	public void testUploadofNotaZipArchieve() throws Exception {
		String errorMessage = null;
		
		HttpServletRequest request = new MockHttpServletRequest(new MockServletContext(), "POST", "/module/owa/addApp.htm");
		URL url = OpenmrsClassLoader.getInstance().getResource("testing");

		try(ZipFile zip = new ZipFile(new File(url.getFile()))){
			
		}catch(Exception e){
			errorMessage = e.getMessage();
		}		
		
		MockMultipartFile multifile = new MockMultipartFile("testFile", "testing", null, new FileInputStream(url.getFile()));
		AddAppController controller = (AddAppController) applicationContext.getBean("addAppController");
		controller.upload(multifile, request);
		Assert.assertEquals(errorMessage, request.getSession().getAttribute(WebConstants.OPENMRS_ERROR_ATTR));
	}
	
	@Test
	public void testUploadofEmptyZipFile() throws Exception {
		HttpServletRequest request = new MockHttpServletRequest(new MockServletContext(), "POST", "/module/owa/addApp.htm");
		FileInputStream file = new FileInputStream(new File("src/test/resources/Blank_Zip.zip".replace("/", File.separator)));
		MockMultipartFile multifile = new MockMultipartFile("testFile", "Blank_Zip.zip", null, file);
		AddAppController controller = (AddAppController) applicationContext.getBean("addAppController");
		controller.upload(multifile, request);
		Assert.assertEquals(Context.getMessageSourceService().getMessage("owa.blank_zip"), request.getSession().getAttribute(WebConstants.OPENMRS_ERROR_ATTR));
	}
	
	@Test
	public void testUploadofZipFilewithoutManifest() throws Exception {
		HttpServletRequest request = new MockHttpServletRequest(new MockServletContext(), "POST", "/module/owa/addApp.htm");
		FileInputStream file = new FileInputStream(new File("src/test/resources/Zipwithoutmanifest.zip".replace("/",
		    File.separator)));
		MockMultipartFile multifile = new MockMultipartFile("testFile", "Zipwithoutmanifest.zip", "application/zip,.zip",
		        file);
		AddAppController controller = (AddAppController) applicationContext.getBean("addAppController");
		controller.upload(multifile, request);
		Assert.assertEquals(Context.getMessageSourceService().getMessage("owa.manifest_not_found"), request.getSession().getAttribute(WebConstants.OPENMRS_ERROR_ATTR));
	}
	
	@Test
	public void testUploadofZipFilewithProperManifest() throws Exception {
		HttpServletRequest request = new MockHttpServletRequest(new MockServletContext(), "POST", "/module/owa/addApp.htm");
		FileInputStream file = new FileInputStream(new File("src/test/resources/designer.zip".replace("/", File.separator)));
		MockMultipartFile multifile = new MockMultipartFile("testFile", "designer.zip", "application/zip,.zip", file);
		AddAppController controller = (AddAppController) applicationContext.getBean("addAppController");
		controller.upload(multifile, request);
		Assert.assertEquals(Context.getMessageSourceService().getMessage("owa.app_installed"), request.getSession().getAttribute(WebConstants.OPENMRS_MSG_ATTR));
	}
	
}
