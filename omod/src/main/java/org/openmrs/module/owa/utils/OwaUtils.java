/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0 + Health disclaimer. If a copy of the MPL was not distributed with
 * this file, You can obtain one at http://license.openmrs.org
 */
package org.openmrs.module.owa.utils;

import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang.StringUtils;

/**
 * This class contains utility methods that support various actions that affect OWAs for example OWA
 * installation
 */
public class OwaUtils {
	
	/**
	 * Gets the file name from the OWA installation url
	 * 
	 * @param installUrl URL to where the OWA zip can be downloaded
	 * @return the file name of the owa, or null if {@code file_path=} is not followed by ".zip"
	 */
	public static String getFileName(String installUrl) {
		String passedFileName = null;
		if (installUrl.contains("file_path=")) {
			passedFileName = StringUtils.substringBetween(installUrl, "file_path=", ".zip");
			if (passedFileName == null) {
				return null;
			}
		} else {
			passedFileName = FilenameUtils.getName(installUrl);
		}
		return removeVersionNumber(passedFileName);
	}
	
	/**
	 * Removes the version number from the file name of the OWA
	 * 
	 * @param passedFileName File name of owa that may contain owa version number
	 * @return the file name of the owa with the version number removed
	 */
	public static String removeVersionNumber(String passedFileName) {
		String[] tokens = passedFileName.split("((-|[_])+[0-9])|[\\s]");
		String fileName = tokens[0];
		if (fileName != null && !fileName.contains(".zip")) {
			fileName += ".zip";
		}
		return fileName;
	}
	
	/**
	 * Ensures {@code fileName} is a plain file name that cannot resolve outside the directory it is written
	 * to: it must be non-empty, contain no / or \ separators or NUL characters, and not be "." or "..".
	 * 
	 * @param fileName the client-supplied file name
	 * @return {@code fileName}, unchanged
	 * @throws InvalidAppFileException if {@code fileName} is not a plain file name
	 */
	public static String validateFileName(String fileName) throws InvalidAppFileException {
		if (StringUtils.isEmpty(fileName) || fileName.indexOf('\0') >= 0
		        || !fileName.equals(FilenameUtils.getName(fileName)) || ".".equals(fileName)
		        || "..".equals(fileName)) {
			throw new InvalidAppFileException("Invalid file name: " + fileName);
		}
		return fileName;
	}
	
}
