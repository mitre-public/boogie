package org.mitre.tdp.boogie.arinc;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mitre.tdp.boogie.CourseReference;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.arinc.model.ArincCourse;
import org.mitre.tdp.boogie.arinc.v18.field.OutboundMagneticCourse;

class TestArincCourse {

  @Test
  void parsesPublishedDegreesAndReferences() {
    ArincRecord record = new ArincRecord("125T1250    BADT", ArincRecord.FieldLayout.from(List.of(
        new RecordField<>("trueCourse", new OutboundMagneticCourse()),
        new RecordField<>("magneticCourse", new OutboundMagneticCourse()),
        new RecordField<>("blankCourse", new OutboundMagneticCourse()),
        new RecordField<>("invalidCourse", new OutboundMagneticCourse())
    )));

    assertAll(
        () -> assertEquals(ArincCourse.trueCourse(125), ArincCourse.parse(record, "trueCourse").orElseThrow()),
        () -> assertEquals(ArincCourse.magnetic(125), ArincCourse.parse(record, "magneticCourse").orElseThrow()),
        () -> assertTrue(ArincCourse.parse(record, "blankCourse").isEmpty()),
        () -> assertTrue(ArincCourse.parse(record, "invalidCourse").isEmpty()),
        () -> assertTrue(ArincCourse.parse(record, "missingCourse").isEmpty())
    );
  }

  @Test
  void parentDeclarationChangesOnlyUnmarkedReference() {
    ArincCourse unmarked = ArincCourse.magnetic(125);
    ArincCourse explicitTrue = ArincCourse.trueCourse(126);
    ArincCourse inheritedTrue = unmarked.withDefaultReference(CourseReference.TRUE);

    assertAll(
        () -> assertEquals(ArincCourse.trueCourse(125), inheritedTrue),
        () -> assertNotSame(unmarked, inheritedTrue),
        () -> assertEquals(CourseReference.MAGNETIC, unmarked.reference()),
        () -> assertSame(unmarked, unmarked.withDefaultReference(CourseReference.MAGNETIC)),
        () -> assertSame(explicitTrue, explicitTrue.withDefaultReference(CourseReference.MAGNETIC)),
        () -> assertSame(explicitTrue, explicitTrue.withDefaultReference(CourseReference.TRUE))
    );
  }

  @Test
  void toTrueAppliesVariationOnlyToMagneticCourses() {
    MagneticVariation variation = MagneticVariation.ofDegrees(-12.0);
    assertAll(
        () -> assertEquals(125.0, ArincCourse.trueCourse(125).toTrue(variation).inDegrees(), 1e-9),
        () -> assertEquals(113.0, ArincCourse.magnetic(125).toTrue(variation).inDegrees(), 1e-9)
    );
  }
}
