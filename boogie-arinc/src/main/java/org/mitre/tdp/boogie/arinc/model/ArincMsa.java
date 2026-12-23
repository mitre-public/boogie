package org.mitre.tdp.boogie.arinc.model;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.mitre.tdp.boogie.arinc.v18.field.CustomerAreaCode;
import org.mitre.tdp.boogie.arinc.v18.field.MagneticTrueIndicator;
import org.mitre.tdp.boogie.arinc.v18.field.RecordType;
import org.mitre.tdp.boogie.arinc.v18.field.SectionCode;

/**
 * Airport (PS) or heliport (HS) minimum sector altitude primary record.
 * The owner is identified by airportIdentifier/airportIcaoRegion for both sections.
 * MSA records identify a center and optional multiple code, not a procedure identifier.
 */
public final class ArincMsa implements ArincModel {

  private final RecordType recordType;
  private final CustomerAreaCode customerAreaCode;
  private final SectionCode sectionCode;
  private final String airportIdentifier;
  private final String airportIcaoRegion;
  private final String subSectionCode;
  private final String centerFixIdentifier;
  private final String centerFixIcaoRegion;
  private final SectionCode centerFixSectionCode;
  private final String centerFixSubSectionCode;
  private final String multipleCode;
  private final String continuationRecordNumber;
  private final MagneticTrueIndicator magneticTrueIndicator;
  private final List<ArincMsaSector> sectors;
  private final Integer fileRecordNumber;
  private final String lastUpdatedCycle;

  private ArincMsa(Builder builder) {
    this.recordType = builder.recordType;
    this.customerAreaCode = builder.customerAreaCode;
    this.sectionCode = builder.sectionCode;
    this.airportIdentifier = builder.airportIdentifier;
    this.airportIcaoRegion = builder.airportIcaoRegion;
    this.subSectionCode = builder.subSectionCode;
    this.centerFixIdentifier = builder.centerFixIdentifier;
    this.centerFixIcaoRegion = builder.centerFixIcaoRegion;
    this.centerFixSectionCode = builder.centerFixSectionCode;
    this.centerFixSubSectionCode = builder.centerFixSubSectionCode;
    this.multipleCode = builder.multipleCode;
    this.continuationRecordNumber = builder.continuationRecordNumber;
    this.magneticTrueIndicator = builder.magneticTrueIndicator;
    this.sectors = List.copyOf(builder.sectors);
    this.fileRecordNumber = builder.fileRecordNumber;
    this.lastUpdatedCycle = builder.lastUpdatedCycle;
  }

  public static Builder builder() {
    return new Builder();
  }

  public Builder toBuilder() {
    return builder()
        .recordType(recordType)
        .customerAreaCode(customerAreaCode)
        .sectionCode(sectionCode)
        .airportIdentifier(airportIdentifier)
        .airportIcaoRegion(airportIcaoRegion)
        .subSectionCode(subSectionCode)
        .centerFixIdentifier(centerFixIdentifier)
        .centerFixIcaoRegion(centerFixIcaoRegion)
        .centerFixSectionCode(centerFixSectionCode)
        .centerFixSubSectionCode(centerFixSubSectionCode)
        .multipleCode(multipleCode)
        .continuationRecordNumber(continuationRecordNumber)
        .magneticTrueIndicator(magneticTrueIndicator)
        .sectors(sectors)
        .fileRecordNumber(fileRecordNumber)
        .lastUpdatedCycle(lastUpdatedCycle);
  }

  public RecordType recordType() {
    return recordType;
  }

  public CustomerAreaCode customerAreaCode() {
    return customerAreaCode;
  }

  public SectionCode sectionCode() {
    return sectionCode;
  }

  public String airportIdentifier() {
    return airportIdentifier;
  }

  public String airportIcaoRegion() {
    return airportIcaoRegion;
  }

  public Optional<String> subSectionCode() {
    return Optional.ofNullable(subSectionCode);
  }

  public String centerFixIdentifier() {
    return centerFixIdentifier;
  }

  public String centerFixIcaoRegion() {
    return centerFixIcaoRegion;
  }

  public SectionCode centerFixSectionCode() {
    return centerFixSectionCode;
  }

  public Optional<String> centerFixSubSectionCode() {
    return Optional.ofNullable(centerFixSubSectionCode);
  }

  public Optional<String> multipleCode() {
    return Optional.ofNullable(multipleCode);
  }

  public Optional<String> continuationRecordNumber() {
    return Optional.ofNullable(continuationRecordNumber);
  }

  public MagneticTrueIndicator magneticTrueIndicator() {
    return magneticTrueIndicator;
  }

  public List<ArincMsaSector> sectors() {
    return sectors;
  }

  public Optional<Integer> fileRecordNumber() {
    return Optional.ofNullable(fileRecordNumber);
  }

  public Optional<String> lastUpdatedCycle() {
    return Optional.ofNullable(lastUpdatedCycle);
  }

  @Override
  public boolean equals(Object other) {
    if (this == other) {
      return true;
    }
    if (!(other instanceof ArincMsa that)) {
      return false;
    }
    return Objects.equals(recordType, that.recordType)
        && Objects.equals(customerAreaCode, that.customerAreaCode)
        && Objects.equals(sectionCode, that.sectionCode)
        && Objects.equals(airportIdentifier, that.airportIdentifier)
        && Objects.equals(airportIcaoRegion, that.airportIcaoRegion)
        && Objects.equals(subSectionCode, that.subSectionCode)
        && Objects.equals(centerFixIdentifier, that.centerFixIdentifier)
        && Objects.equals(centerFixIcaoRegion, that.centerFixIcaoRegion)
        && Objects.equals(centerFixSectionCode, that.centerFixSectionCode)
        && Objects.equals(centerFixSubSectionCode, that.centerFixSubSectionCode)
        && Objects.equals(multipleCode, that.multipleCode)
        && Objects.equals(continuationRecordNumber, that.continuationRecordNumber)
        && Objects.equals(magneticTrueIndicator, that.magneticTrueIndicator)
        && Objects.equals(sectors, that.sectors)
        && Objects.equals(fileRecordNumber, that.fileRecordNumber)
        && Objects.equals(lastUpdatedCycle, that.lastUpdatedCycle);
  }

  @Override
  public int hashCode() {
    return Objects.hash(recordType, customerAreaCode, sectionCode, airportIdentifier, airportIcaoRegion, subSectionCode, centerFixIdentifier, centerFixIcaoRegion, centerFixSectionCode, centerFixSubSectionCode, multipleCode, continuationRecordNumber, magneticTrueIndicator, sectors, fileRecordNumber, lastUpdatedCycle);
  }

  @Override
  public String toString() {
    return "ArincMsa{airportIdentifier=" + airportIdentifier + ", centerFixIdentifier=" + centerFixIdentifier
        + ", multipleCode=" + multipleCode + ", sectors=" + sectors + '}';
  }

  public static final class Builder {

    private RecordType recordType;
    private CustomerAreaCode customerAreaCode;
    private SectionCode sectionCode;
    private String airportIdentifier;
    private String airportIcaoRegion;
    private String subSectionCode;
    private String centerFixIdentifier;
    private String centerFixIcaoRegion;
    private SectionCode centerFixSectionCode;
    private String centerFixSubSectionCode;
    private String multipleCode;
    private String continuationRecordNumber;
    private MagneticTrueIndicator magneticTrueIndicator;
    private List<ArincMsaSector> sectors = List.of();
    private Integer fileRecordNumber;
    private String lastUpdatedCycle;

    public Builder recordType(RecordType recordType) {
      this.recordType = recordType;
      return this;
    }

    public Builder customerAreaCode(CustomerAreaCode customerAreaCode) {
      this.customerAreaCode = customerAreaCode;
      return this;
    }

    public Builder sectionCode(SectionCode sectionCode) {
      this.sectionCode = sectionCode;
      return this;
    }

    public Builder airportIdentifier(String airportIdentifier) {
      this.airportIdentifier = airportIdentifier;
      return this;
    }

    public Builder airportIcaoRegion(String airportIcaoRegion) {
      this.airportIcaoRegion = airportIcaoRegion;
      return this;
    }

    public Builder subSectionCode(String subSectionCode) {
      this.subSectionCode = subSectionCode;
      return this;
    }

    public Builder centerFixIdentifier(String centerFixIdentifier) {
      this.centerFixIdentifier = centerFixIdentifier;
      return this;
    }

    public Builder centerFixIcaoRegion(String centerFixIcaoRegion) {
      this.centerFixIcaoRegion = centerFixIcaoRegion;
      return this;
    }

    public Builder centerFixSectionCode(SectionCode centerFixSectionCode) {
      this.centerFixSectionCode = centerFixSectionCode;
      return this;
    }

    public Builder centerFixSubSectionCode(String centerFixSubSectionCode) {
      this.centerFixSubSectionCode = centerFixSubSectionCode;
      return this;
    }

    public Builder multipleCode(String multipleCode) {
      this.multipleCode = multipleCode;
      return this;
    }

    public Builder continuationRecordNumber(String continuationRecordNumber) {
      this.continuationRecordNumber = continuationRecordNumber;
      return this;
    }

    public Builder magneticTrueIndicator(MagneticTrueIndicator magneticTrueIndicator) {
      this.magneticTrueIndicator = magneticTrueIndicator;
      return this;
    }

    public Builder sectors(List<ArincMsaSector> sectors) {
      this.sectors = sectors;
      return this;
    }

    public Builder fileRecordNumber(Integer fileRecordNumber) {
      this.fileRecordNumber = fileRecordNumber;
      return this;
    }

    public Builder lastUpdatedCycle(String lastUpdatedCycle) {
      this.lastUpdatedCycle = lastUpdatedCycle;
      return this;
    }

    public ArincMsa build() {
      return new ArincMsa(this);
    }
  }
}
