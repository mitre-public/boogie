package org.mitre.tdp.boogie.util;

/**
 * Thrown when a published magnetic course cannot be converted to true because no magnetic variation is available: none is
 * published, and there is no fix, navaid, or airport location at which to model one.
 *
 * <p>Real navigation data always supplies one of these, so this signals a problem in the source data, to be fixed by its
 * provider. Procedure assemblers log it, like any other failure assembling one procedure, and skip that procedure.
 */
public final class UnresolvedCourseException extends IllegalStateException {

  public UnresolvedCourseException(String message) {
    super(message);
  }
}
