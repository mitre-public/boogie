package org.mitre.tdp.boogie.arinc.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.mitre.tdp.boogie.LevelsOfService;
import org.mitre.tdp.boogie.arinc.ArincRecord;

/**
 * Reads an approach's {@link LevelsOfService} from its Procedure Data Continuation (application type W), which belongs to the leg
 * encoding the final approach fix.
 *
 * <p>A record fills either its RNP APCH columns (FAS block, LNAV/VNAV, LNAV) or its RNP AR columns (RNP values), never both, so
 * the kind with an authorized level of service is the kind of approach.
 */
public final class ArincLevelsOfService {

  private ArincLevelsOfService() {
  }

  public static boolean isDataContinuation(ArincRecord record) {
    return record.specForField("fasBlockAuthorized").isPresent();
  }

  /**
   * The levels of service a data continuation authorizes: empty if the record isn't one, or if it authorizes none.
   */
  public static Optional<LevelsOfService> fromRecord(ArincRecord record) {
    if (!isDataContinuation(record)) {
      return Optional.empty();
    }

    List<Double> rnp = new ArrayList<>();
    addRnpIfAuthorized(record, "rnpAuthorized1", "rnpLevelOfService1", rnp);
    addRnpIfAuthorized(record, "rnpAuthorized2", "rnpLevelOfService2", rnp);
    addRnpIfAuthorized(record, "rnpAuthorized3", "rnpLevelOfService3", rnp);
    addRnpIfAuthorized(record, "rnpAuthorized4", "rnpLevelOfService4", rnp);
    if (!rnp.isEmpty()) {
      return Optional.of(new LevelsOfService.RnpAr(rnp));
    }

    List<String> names = new ArrayList<>();
    addNameIfAuthorized(record, "fasBlockAuthorized", "fasBlockLevelOfServiceName", names);
    addNameIfAuthorized(record, "lnavVnavAuthorized", "lnavVnavLevelOfServiceName", names);
    addNameIfAuthorized(record, "lnavAuthorized", "lnavLevelOfServiceName", names);
    if (names.isEmpty()) {
      return Optional.empty();
    }
    // Baro-VNAV Not Authorized is a 424-23 field, and there is no 424-23 parser yet.
    return Optional.of(new LevelsOfService.RnpApch(names, remoteAltimeterRestricted(record), Optional.empty()));
  }

  /**
   * Known only in versions that define the column (424-21 on), where a blank flag means no restriction.
   */
  private static Optional<Boolean> remoteAltimeterRestricted(ArincRecord record) {
    return record.specForField("remoteAltimeterFlag").map(spec -> record.optionalField("remoteAltimeterFlag").isPresent());
  }

  private static void addNameIfAuthorized(ArincRecord record, String authorizedField, String nameField, List<String> names) {
    if (isAuthorized(record, authorizedField)) {
      record.<String>optionalField(nameField).ifPresent(names::add);
    }
  }

  /**
   * RNP values parse as doubles (3 * 10^-1), so round off the binary error: 0.3, not 0.30000000000000004.
   */
  private static void addRnpIfAuthorized(ArincRecord record, String authorizedField, String rnpField, List<Double> rnp) {
    if (isAuthorized(record, authorizedField)) {
      record.<Double>optionalField(rnpField).map(value -> Math.round(value * 1e4) / 1e4).ifPresent(rnp::add);
    }
  }

  private static boolean isAuthorized(ArincRecord record, String authorizedField) {
    return record.<String>optionalField(authorizedField).filter("A"::equals).isPresent();
  }
}
