package org.mitre.tdp.boogie.arinc.v18.field;

import static java.util.Objects.checkFromToIndex;

import java.util.Optional;
import java.util.Set;

import org.mitre.tdp.boogie.CourseReference;
import org.mitre.tdp.boogie.arinc.FieldSpec;
import org.mitre.tdp.boogie.arinc.SingleCharacterLookup;

/**
 * The “Magnetic/True Indicator” field is used to indicate if the “Course From” and “Course To” fields of the Cruise Table record and the “Sector Bearing”
 * fields of the MSA and TAA record are in magnetic or true degrees. It is also used in the Airport Record to indicate that all detail and procedures for
 * that airport are included in the data with a reference to either Magnetic North or True North. The field is blank in Airport Record when the data
 * contains a mix of magnetic and true information for the airport.
 */
public enum MagneticTrueIndicator implements FieldSpec<MagneticTrueIndicator> {
  SPEC,
  M,
  T;

  private static final SingleCharacterLookup<MagneticTrueIndicator> VALUES =
      SingleCharacterLookup.of(Set.of("M", "T"), MagneticTrueIndicator::valueOf);

  public Optional<CourseReference> courseReference() {
    return switch (this) {
      case T -> Optional.of(CourseReference.TRUE);
      case M -> Optional.of(CourseReference.MAGNETIC);
      case SPEC -> Optional.empty();
    };
  }

  @Override
  public int fieldLength() {
    return 1;
  }

  @Override
  public String fieldCode() {
    return "5.165";
  }

  @Override
  public Optional<MagneticTrueIndicator> parse(String source, int startOffset, int endOffset) {
    checkFromToIndex(startOffset, endOffset, source.length());
    while (startOffset < endOffset && source.charAt(startOffset) <= ' ') {
      startOffset++;
    }
    while (startOffset < endOffset && source.charAt(endOffset - 1) <= ' ') {
      endOffset--;
    }
    return VALUES.parse(source, startOffset, endOffset);
  }
}
