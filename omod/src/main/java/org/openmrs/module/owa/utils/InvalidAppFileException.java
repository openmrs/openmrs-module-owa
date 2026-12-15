/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0 + Health disclaimer. If a copy of the MPL was not distributed with
 * this file, You can obtain one at http://license.openmrs.org
 */
package org.openmrs.module.owa.utils;

import java.io.IOException;

/**
 * Thrown when the name of an uploaded app file, an entry in its archive, or its deployed name is not valid.
 * Controllers report it as a client error.
 */
public class InvalidAppFileException extends IOException {
	
	public InvalidAppFileException(String message) {
		super(message);
	}
}
