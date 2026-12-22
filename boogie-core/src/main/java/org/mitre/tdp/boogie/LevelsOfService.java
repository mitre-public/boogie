package org.mitre.tdp.boogie;

import static java.util.Objects.requireNonNull;

import java.util.List;
import java.util.Optional;

/**
 * The authorized levels of service (lines of minima) of a final approach, by the kind of approach they belong to. A final approach
 * has one kind or the other, never both; levels of service that aren't authorized are left out, and a final approach with none
 * authorized has no {@link LevelsOfService}.
 *
 * <p>In ARINC 424 these come from the approach's Procedure Data Continuation record (sections 4.1.9.5 and 4.2.3.5), which fills
 * either its RNP APCH columns or its RNP AR columns.
 */
public sealed interface LevelsOfService {

  /**
   * An RNP APCH approach (e.g. one titled RNAV (GPS)).
   *
   * @param authorized                the authorized lines of minima in published order (FAS block, LNAV/VNAV, LNAV), e.g.
   *                                  {@code LPV}, {@code LPV200}, {@code LP}, {@code LNAV/VNAV}, {@code LNAV} (ARINC 424 sections
   *                                  5.275 and 5.276)
   * @param remoteAltimeterRestricted LNAV/VNAV isn't authorized when a remote altimeter setting is in use; its minima then apply
   *                                  only with the local altimeter setting (424 section 5.308). Empty when the source doesn't
   *                                  carry the flag.
   * @param baroVnavNotAuthorized     Baro-VNAV isn't authorized for the LNAV/VNAV minima, which can then be flown only with SBAS
   *                                  vertical guidance (424 section 5.155). Empty when the source doesn't carry the flag.
   */
  record RnpApch(List<String> authorized, Optional<Boolean> remoteAltimeterRestricted, Optional<Boolean> baroVnavNotAuthorized) implements LevelsOfService {

    public RnpApch {
      authorized = List.copyOf(requireNonNull(authorized));
      requireNonNull(remoteAltimeterRestricted);
      requireNonNull(baroVnavNotAuthorized);
    }
  }

  /**
   * An RNP AR approach.
   *
   * @param authorized the authorized RNP values in nm, the least restrictive first as published, e.g. {@code [0.3, 0.15]} (424 section 5.296)
   */
  record RnpAr(List<Double> authorized) implements LevelsOfService {

    public RnpAr {
      authorized = List.copyOf(requireNonNull(authorized));
    }
  }
}
