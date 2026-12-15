package org.openmrs.module.owa.utils;

import org.junit.Assert;
import org.junit.Test;

public class OwaUtilsTest {
	
	@Test
	public void testgetFileNameWithNoQueryString() {
		String testString = "https://dl.bintray.com/openmrs/owa/cohortbuilder-1.0.0-beta.zip";
		String fileName = OwaUtils.getFileName(testString);
		Assert.assertEquals(fileName, "cohortbuilder.zip");
	}
	
	@Test
	public void testgetFileNameWithQueryString() {
		String testString = "https://bintray.com/openmrs/owa/download_file?file_path=cohortbuilder-1.0.0-beta.zip";
		String fileName = OwaUtils.getFileName(testString);
		Assert.assertEquals(fileName, "cohortbuilder.zip");
	}
	
	@Test
	public void getFileName_shouldReturnNullWhenFilePathHasNoZipAfterIt() {
		Assert.assertNull(OwaUtils.getFileName("https://example.org/owa.zip?file_path=cohortbuilder"));
	}
	
	@Test
	public void testRemoveVersionNumber() {
		String testString = "cohortbuilder-1.0.0-beta.zip";
		String fileName = OwaUtils.removeVersionNumber(testString);
		Assert.assertEquals(fileName, "cohortbuilder.zip");
	}
	
	@Test
	public void validateFileName_shouldAcceptPlainFileNames() throws Exception {
		Assert.assertEquals("designer.zip", OwaUtils.validateFileName("designer.zip"));
		Assert.assertEquals("..designer.zip", OwaUtils.validateFileName("..designer.zip"));
	}
	
	@Test
	public void validateFileName_shouldRejectNamesThatCanLeaveTheirDirectory() {
		for (String name : new String[] { null, "", ".", "..", "../a.zip", "a/b.zip", "..\\a.zip", "a\\b.zip",
		        "/a.zip", "a\u0000b.zip" }) {
			try {
				OwaUtils.validateFileName(name);
				Assert.fail("expected InvalidAppFileException for " + name);
			}
			catch (InvalidAppFileException expected) {}
		}
	}
	
}
