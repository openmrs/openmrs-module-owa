package org.openmrs.module.owa.web.controller;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;
import org.openmrs.GlobalProperty;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.context.Context;
import org.openmrs.api.context.ServiceContext;
import org.openmrs.messagesource.MessageSourceService;
import org.openmrs.module.ModuleConstants;
import org.openmrs.module.ModuleUtil;
import org.openmrs.module.owa.App;
import org.openmrs.module.owa.AppManager;
import org.openmrs.web.WebConstants;
import org.openmrs.web.test.BaseModuleWebContextSensitiveTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockServletContext;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.File;
import java.io.FileInputStream;
import java.nio.file.Files;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import java.util.List;

public class OwaRestControllerTest extends BaseModuleWebContextSensitiveTest {
	
	MessageSourceService originalMessageSourceService;
	
	MessageSourceService messageSourceService;
	
	Properties originalRuntimeProperties;
	
	public OwaRestControllerTest() {
		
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
	
	private OwaRestController getController() {
		return (OwaRestController) applicationContext.getBean("owaRestController");
	}
	
	private MockMultipartFile designerZip(String originalFilename) throws Exception {
		return new MockMultipartFile("file", originalFilename, "application/zip",
		        new FileInputStream(new File("src/test/resources/designer.zip")));
	}
	
	@Test
	public void upload_shouldReturnForbiddenWhenWebAdminIsDisabled() throws Exception {
		setAllowWebAdmin(false);
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/rest/owa/addapp");
		MockHttpServletResponse response = new MockHttpServletResponse();
		
		File owaDir = useTempAppFolder();
		
		getController().upload(designerZip("owa-forbidden-upload.zip"), request, response);
		
		Assert.assertEquals(403, response.getStatus());
		Assert.assertArrayEquals(new String[0], owaDir.list());
	}
	
	@Test
	public void install_shouldReturnForbiddenWhenWebAdminIsDisabled() throws Exception {
		setAllowWebAdmin(false);
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/rest/owa/installapp");
		MockHttpServletResponse response = new MockHttpServletResponse();
		String url = new File("src/test/resources/designer.zip").getAbsoluteFile().toURI().toString()
		        + "#file_path=owa-forbidden-install.zip";
		
		File owaDir = useTempAppFolder();
		
		ResponseEntity<List<App>> result = getController().install(new InstallAppRequestObject(url), request, response);
		
		Assert.assertEquals(HttpStatus.FORBIDDEN, result.getStatusCode());
		Assert.assertArrayEquals(new String[0], owaDir.list());
	}
	
	@Test
	public void upload_shouldReturnBadRequestForFileNameWithDirectory() throws Exception {
		File owaDir = useTempAppFolder();
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/rest/owa/addapp");
		MockHttpServletResponse response = new MockHttpServletResponse();
		// this fixture sets deployed.owa.name, so the upload's file name is only rejected by the controller
		MockMultipartFile upload = new MockMultipartFile("file", "../owa-other-dir-test.zip", "application/zip",
		        new FileInputStream(new File("src/test/resources/refapp-uicommons-customized.zip")));
		
		getController().upload(upload, request, response);
		
		Assert.assertEquals(400, response.getStatus());
		Assert.assertArrayEquals(new String[0], owaDir.list());
	}
	
	@Test
	public void install_shouldReturnBadRequestForFilePathWithDirectory() throws Exception {
		File inParent = new File(ModuleUtil.getModuleRepository().getParentFile(), "owa-other-dir-test.zip");
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/rest/owa/installapp");
		MockHttpServletResponse response = new MockHttpServletResponse();
		// the fragment is ignored when opening a file: URL, but OwaUtils.getFileName() still reads file_path from it
		// refapp-uicommons-customized.zip sets deployed.owa.name, so file_path only reaches insertModuleFile
		String url = new File("src/test/resources/refapp-uicommons-customized.zip").getAbsoluteFile().toURI()
		        .toString() + "#file_path=../owa-other-dir-test.zip";
		try {
			ResponseEntity<List<App>> result = getController().install(new InstallAppRequestObject(url), request,
			    response);
			
			Assert.assertEquals(HttpStatus.BAD_REQUEST, result.getStatusCode());
			Assert.assertFalse(inParent.exists());
		}
		finally {
			inParent.delete();
		}
	}
	
	@Test
	public void install_shouldReturnBadRequestWhenFilePathHasNoZipAfterIt() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/rest/owa/installapp");
		MockHttpServletResponse response = new MockHttpServletResponse();
		String url = new File("src/test/resources/designer.zip").getAbsoluteFile().toURI().toString()
		        + "#file_path=designer";
		
		ResponseEntity<List<App>> result = getController().install(new InstallAppRequestObject(url), request, response);
		
		Assert.assertEquals(HttpStatus.BAD_REQUEST, result.getStatusCode());
	}
	
	@Test
	public void upload_shouldReturnBadRequestForInvalidArchiveEntry() throws Exception {
		File zip = File.createTempFile("owa-invalid-entry", ".zip");
		try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(zip))) {
			out.putNextEntry(new ZipEntry("manifest.webapp"));
			out.write("{\"name\":\"invalid-entry\"}".getBytes("UTF-8"));
			out.closeEntry();
			out.putNextEntry(new ZipEntry("../other-dir.txt"));
			out.write("content".getBytes("UTF-8"));
			out.closeEntry();
		}
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/rest/owa/addapp");
		MockHttpServletResponse response = new MockHttpServletResponse();
		try {
			getController().upload(
			    new MockMultipartFile("file", "invalid-entry.zip", "application/zip", new FileInputStream(zip)), request,
			    response);
			
			Assert.assertEquals(400, response.getStatus());
		}
		finally {
			zip.delete();
		}
	}
	
	@Test
	public void upload_shouldDeleteTempFileWhenSavingUploadFails() throws Exception {
		MockMultipartFile failing = new MockMultipartFile("file", "designer.zip", "application/zip", new byte[] { 1 }) {
			
			@Override
			public void transferTo(File dest) throws IOException {
				throw new IOException("disk full");
			}
		};
		int before = countTempUploads();
		
		try {
			getController().upload(failing, new MockHttpServletRequest("POST", "/rest/owa/addapp"),
			    new MockHttpServletResponse());
		}
		catch (IOException expected) {}
		
		Assert.assertEquals(before, countTempUploads());
	}
	
	private int countTempUploads() {
		String[] uploads = new File(System.getProperty("java.io.tmpdir")).list((dir, name) -> name.startsWith("owa-upload"));
		return uploads == null ? 0 : uploads.length;
	}
	
	@Test
	public void install_shouldReturnBadRequestForInvalidDeployedName() throws Exception {
		File zip = File.createTempFile("owa-invalid-deployed-name", ".zip");
		try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(zip))) {
			out.putNextEntry(new ZipEntry("manifest.webapp"));
			out.write("{\"name\":\"invalid\",\"deployed.owa.name\":\"../owa-other-dir-app\"}".getBytes("UTF-8"));
			out.closeEntry();
		}
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/rest/owa/installapp");
		MockHttpServletResponse response = new MockHttpServletResponse();
		String url = zip.toURI().toString() + "#file_path=owa-invalid-deployed-name.zip";
		try {
			ResponseEntity<List<App>> result = getController().install(new InstallAppRequestObject(url), request,
			    response);
			
			Assert.assertEquals(HttpStatus.BAD_REQUEST, result.getStatusCode());
			Assert.assertEquals("Invalid file name: ../owa-other-dir-app",
			    request.getSession().getAttribute(WebConstants.OPENMRS_ERROR_ATTR));
		}
		finally {
			zip.delete();
		}
	}
	
	@Test(expected = APIAuthenticationException.class)
	public void updateSettings_shouldRequireManageGlobalPropertiesPrivilege() throws Exception {
		Context.logout();
		Context.addProxyPrivilege("Manage OWA");
		List<GlobalProperty> settings = new ArrayList<>(Collections.singletonList(new GlobalProperty(
		        AppManager.KEY_APP_FOLDER_PATH, "/tmp/elsewhere")));
		
		getController().updateSettings(settings);
	}
	
	@Test
	public void getAppList_shouldNotReturnNull() throws Exception {
		OwaRestController controller = (OwaRestController) applicationContext.getBean("owaRestController");
		Assert.assertNotNull(controller.getAppList());
	}
	
	@Test
	public void getSettings_shouldNotReturnNull() throws Exception {
		OwaRestController controller = (OwaRestController) applicationContext.getBean("owaRestController");
		Assert.assertNotNull(controller.getSettings());
	}
	
	@Test
	public void updateSettings_shouldNotReturnNull() throws Exception {
		OwaRestController controller = (OwaRestController) applicationContext.getBean("owaRestController");
		List<GlobalProperty> settings = Context.getAdministrationService().getAllGlobalProperties();
		Assert.assertNotNull(controller.updateSettings(settings));
	}
	
	/**
	 * OwaRestController upload method test casing.
	 */
	@Test
	public void upload_caseProtectedOrNotAZipFile() throws Exception {
		String errorMessage = null;
		HttpServletRequest request = new MockHttpServletRequest(new MockServletContext(), "POST", "/rest/owa/addapp");
		HttpServletResponse response = new MockHttpServletResponse();
		FileInputStream file = new FileInputStream(new File("src/test/resources/testing".replace("/", File.separator)));
		
		try(ZipFile zip = new ZipFile(new File("src/test/resources/testing".replace("/", File.separator)))){
			
		}catch(Exception e){
			errorMessage = e.getMessage();
		}		
		
		MockMultipartFile mmf = new MockMultipartFile("nonZipFile", "testing", null, file);
		OwaRestController controller = (OwaRestController) applicationContext.getBean("owaRestController");
		controller.upload(mmf, request, response);
		Assert.assertEquals(errorMessage , request.getSession().getAttribute(WebConstants.OPENMRS_ERROR_ATTR));
	}
	
	@Test
	public void upload_caseEmptyZipFile() throws Exception {
		HttpServletRequest request = new MockHttpServletRequest(new MockServletContext(), "POST", "/rest/owa/addapp");
		HttpServletResponse response = new MockHttpServletResponse();
		FileInputStream file = new FileInputStream(new File("src/test/resources/Blank_Zip.zip".replace("/", File.separator)));
		MockMultipartFile mmf = new MockMultipartFile("emptyZipFile", "Blank_Zip.zip", null, file);
		OwaRestController controller = (OwaRestController) applicationContext.getBean("owaRestController");
		controller.upload(mmf, request, response);
		Assert.assertEquals(Context.getMessageSourceService().getMessage("owa.blank_zip"), request.getSession().getAttribute(WebConstants.OPENMRS_ERROR_ATTR));
	}
	
	@Test
	public void upload_caseZipFileWithoutManifest() throws Exception {
		HttpServletRequest request = new MockHttpServletRequest(new MockServletContext(), "POST", "/rest/owa/addapp");
		HttpServletResponse response = new MockHttpServletResponse();
		FileInputStream file = new FileInputStream(new File("src/test/resources/Zipwithoutmanifest.zip".replace("/",
		    File.separator)));
		MockMultipartFile mmf = new MockMultipartFile("zipFileNoManifest", "Zipwithoutmanifest.zip", "application/zip,.zip",
		        file);
		OwaRestController controller = (OwaRestController) applicationContext.getBean("owaRestController");
		controller.upload(mmf, request, response);
		Assert.assertEquals(Context.getMessageSourceService().getMessage("owa.manifest_not_found"), request.getSession().getAttribute(WebConstants.OPENMRS_ERROR_ATTR));
	}
	
	@Test
	public void upload_caseProperZipFile() throws Exception {
		HttpServletRequest request = new MockHttpServletRequest(new MockServletContext(), "POST", "/rest/owa/addapp");
		HttpServletResponse response = new MockHttpServletResponse();
		FileInputStream file = new FileInputStream(new File("src/test/resources/designer.zip".replace("/", File.separator)));
		MockMultipartFile multifile = new MockMultipartFile("properZipFile", "designer-1.0.0.zip", "application/zip,.zip",
		        file);
		OwaRestController controller = (OwaRestController) applicationContext.getBean("owaRestController");
		controller.upload(multifile, request, response);
		Assert.assertEquals(Context.getMessageSourceService().getMessage("owa.app_installed"), request.getSession().getAttribute(WebConstants.OPENMRS_MSG_ATTR));
	}
	
	@Test
	public void install_rightDownloadUrl() throws Exception {
		HttpServletRequest request = new MockHttpServletRequest(new MockServletContext(), "POST", "/rest/owa/installapp");
		HttpServletResponse response = new MockHttpServletResponse();
		String downloadUrl = "https://openmrs.jfrog.io/artifactory/owa/org/openmrs/owa/cohortbuilder/1.0.0/cohortbuilder-1.0.0.zip";
		OwaRestController controller = (OwaRestController) applicationContext.getBean("owaRestController");
		InstallAppRequestObject requestData = new InstallAppRequestObject(downloadUrl);
		ResponseEntity<List<App>> appList = controller.install(requestData, request, response);
		Assert.assertEquals(Context.getMessageSourceService().getMessage("owa.app_installed"), request.getSession().getAttribute(WebConstants.OPENMRS_MSG_ATTR));
	}
	
	@Test
	public void install_wrongDownloadUrl() throws Exception {
		HttpServletRequest request = new MockHttpServletRequest(new MockServletContext(), "POST", "/rest/owa/installapp");
		HttpServletResponse response = new MockHttpServletResponse();
		String downloadUrl = "https://bintray.com/openmrs/owa/download_file?file_path=notAZip.zip";
		OwaRestController controller = (OwaRestController) applicationContext.getBean("owaRestController");
		InstallAppRequestObject requestData = new InstallAppRequestObject(downloadUrl);
		ResponseEntity<List<App>> appList = controller.install(requestData, request, response);
		Assert.assertEquals(Context.getMessageSourceService().getMessage("owa.not_a_zip"), request.getSession().getAttribute(WebConstants.OPENMRS_ERROR_ATTR));
	}
	
	@Test
	public void install_missingFilePath() throws Exception {
		HttpServletRequest request = new MockHttpServletRequest(new MockServletContext(), "POST", "/rest/owa/installapp");
		HttpServletResponse response = new MockHttpServletResponse();
		String downloadUrl = "https://bintray.com/openmrs/owa/download_file";
		OwaRestController controller = (OwaRestController) applicationContext.getBean("owaRestController");
		InstallAppRequestObject requestData = new InstallAppRequestObject(downloadUrl);
		ResponseEntity<List<App>> appList = controller.install(requestData, request, response);
		Assert.assertEquals(Context.getMessageSourceService().getMessage("owa.invalid_owa_Url"), request.getSession().getAttribute(WebConstants.OPENMRS_ERROR_ATTR));
	}
	
	@Test
	public void install_urlEndsWithFileName() throws Exception {
		HttpServletRequest request = new MockHttpServletRequest(new MockServletContext(), "POST", "/rest/owa/installapp");
		HttpServletResponse response = new MockHttpServletResponse();
		String downloadUrl = "https://openmrs.jfrog.io/artifactory/owa/org/openmrs/owa/cohortbuilder/1.0.0/cohortbuilder-1.0.0.zip";
		OwaRestController controller = (OwaRestController) applicationContext.getBean("owaRestController");
		InstallAppRequestObject requestData = new InstallAppRequestObject(downloadUrl);
		ResponseEntity<List<App>> appList = controller.install(requestData, request, response);
		Assert.assertEquals(Context.getMessageSourceService().getMessage("owa.app_installed"), request.getSession().getAttribute(WebConstants.OPENMRS_MSG_ATTR));
	}
	
	@Test
	public void allowWebAdmin_shouldNotReturnNull() {
		HttpServletRequest request = new MockHttpServletRequest(new MockServletContext(), "GET",
		        "/rest/owa/allowModuleWebUpload");
		HttpServletResponse response = new MockHttpServletResponse();
		boolean allowModuleWebUpload = ModuleUtil.allowAdmin();
		OwaRestController controller = (OwaRestController) applicationContext.getBean("owaRestController");
		boolean allowAdmin = controller.allowWebAdmin(request, response);
		Assert.assertNotNull(allowAdmin);
		Assert.assertEquals(allowModuleWebUpload, allowAdmin);
	}
}
