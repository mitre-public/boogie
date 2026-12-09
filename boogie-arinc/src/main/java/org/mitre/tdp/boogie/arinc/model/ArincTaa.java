package org.mitre.tdp.boogie.arinc.model;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.mitre.tdp.boogie.arinc.v18.field.CustomerAreaCode;
import org.mitre.tdp.boogie.arinc.v18.field.MagneticTrueIndicator;
import org.mitre.tdp.boogie.arinc.v18.field.RecordType;
import org.mitre.tdp.boogie.arinc.v18.field.SectionCode;
import org.mitre.tdp.boogie.arinc.v21.field.ProcedureDesignAircraftCategoryOrType;

/**
 * Airport/heliport terminal arrival altitude (PK/HK) primary record.
 * Radii refer to the TAA waypoint; sector bearings refer to the center TAA waypoint in supplements 18–20,
 * or the explicit sector-bearing waypoint in supplements 21 onward.
 */
public final class ArincTaa implements ArincModel {
  private final RecordType recordType;
  private final CustomerAreaCode customerAreaCode;
  private final SectionCode sectionCode;
  private final String subSectionCode;
  private final String airportIdentifier;
  private final String airportIcaoRegion;
  private final String approachIdentifier;
  private final String taaSectorIdentifier;
  private final String taaIafWaypointIdentifier;
  private final String taaIafWaypointIcaoRegion;
  private final SectionCode taaIafWaypointSectionCode;
  private final String taaIafWaypointSubSectionCode;
  private final String continuationRecordNumber;
  private final MagneticTrueIndicator magneticTrueIndicator;
  private final String sectorBearingWaypointIdentifier;
  private final String sectorBearingWaypointIcaoRegion;
  private final SectionCode sectorBearingWaypointSectionCode;
  private final String sectorBearingWaypointSubSectionCode;
  private final ProcedureDesignAircraftCategoryOrType procedureDesignAircraftCategoryOrType;
  private final String routeTypeQualifier1;
  private final String routeTypeQualifier2;
  private final Integer fileRecordNumber;
  private final String lastUpdatedCycle;
  private final List<ArincTaaSector> sectors;

  private ArincTaa(Builder builder) {
    this.recordType = builder.recordType;
    this.customerAreaCode = builder.customerAreaCode;
    this.sectionCode = builder.sectionCode;
    this.subSectionCode = builder.subSectionCode;
    this.airportIdentifier = builder.airportIdentifier;
    this.airportIcaoRegion = builder.airportIcaoRegion;
    this.approachIdentifier = builder.approachIdentifier;
    this.taaSectorIdentifier = builder.taaSectorIdentifier;
    this.taaIafWaypointIdentifier = builder.taaIafWaypointIdentifier;
    this.taaIafWaypointIcaoRegion = builder.taaIafWaypointIcaoRegion;
    this.taaIafWaypointSectionCode = builder.taaIafWaypointSectionCode;
    this.taaIafWaypointSubSectionCode = builder.taaIafWaypointSubSectionCode;
    this.continuationRecordNumber = builder.continuationRecordNumber;
    this.magneticTrueIndicator = builder.magneticTrueIndicator;
    this.sectorBearingWaypointIdentifier = builder.sectorBearingWaypointIdentifier;
    this.sectorBearingWaypointIcaoRegion = builder.sectorBearingWaypointIcaoRegion;
    this.sectorBearingWaypointSectionCode = builder.sectorBearingWaypointSectionCode;
    this.sectorBearingWaypointSubSectionCode = builder.sectorBearingWaypointSubSectionCode;
    this.procedureDesignAircraftCategoryOrType = builder.procedureDesignAircraftCategoryOrType;
    this.routeTypeQualifier1 = builder.routeTypeQualifier1;
    this.routeTypeQualifier2 = builder.routeTypeQualifier2;
    this.fileRecordNumber = builder.fileRecordNumber;
    this.lastUpdatedCycle = builder.lastUpdatedCycle;
    this.sectors = List.copyOf(builder.sectors);
  }

  public static Builder builder() {
    return new Builder();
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

  public Optional<String> subSectionCode() {
    return Optional.ofNullable(subSectionCode);
  }

  public String airportIdentifier() {
    return airportIdentifier;
  }

  public String airportIcaoRegion() {
    return airportIcaoRegion;
  }

  public String approachIdentifier() {
    return approachIdentifier;
  }

  public String taaSectorIdentifier() {
    return taaSectorIdentifier;
  }

  public String taaIafWaypointIdentifier() {
    return taaIafWaypointIdentifier;
  }

  public String taaIafWaypointIcaoRegion() {
    return taaIafWaypointIcaoRegion;
  }

  public SectionCode taaIafWaypointSectionCode() {
    return taaIafWaypointSectionCode;
  }

  public String taaIafWaypointSubSectionCode() {
    return taaIafWaypointSubSectionCode;
  }

  public Optional<String> continuationRecordNumber() {
    return Optional.ofNullable(continuationRecordNumber);
  }

  public Optional<MagneticTrueIndicator> magneticTrueIndicator() {
    return Optional.ofNullable(magneticTrueIndicator);
  }

  public Optional<String> sectorBearingWaypointIdentifier() {
    return Optional.ofNullable(sectorBearingWaypointIdentifier);
  }

  public Optional<String> sectorBearingWaypointIcaoRegion() {
    return Optional.ofNullable(sectorBearingWaypointIcaoRegion);
  }

  public Optional<SectionCode> sectorBearingWaypointSectionCode() {
    return Optional.ofNullable(sectorBearingWaypointSectionCode);
  }

  public Optional<String> sectorBearingWaypointSubSectionCode() {
    return Optional.ofNullable(sectorBearingWaypointSubSectionCode);
  }

  public Optional<ProcedureDesignAircraftCategoryOrType> procedureDesignAircraftCategoryOrType() {
    return Optional.ofNullable(procedureDesignAircraftCategoryOrType);
  }

  public Optional<String> routeTypeQualifier1() {
    return Optional.ofNullable(routeTypeQualifier1);
  }

  public Optional<String> routeTypeQualifier2() {
    return Optional.ofNullable(routeTypeQualifier2);
  }

  public Optional<Integer> fileRecordNumber() {
    return Optional.ofNullable(fileRecordNumber);
  }

  public Optional<String> lastUpdatedCycle() {
    return Optional.ofNullable(lastUpdatedCycle);
  }

  public List<ArincTaaSector> sectors() {
    return sectors;
  }

  public Builder toBuilder() {
    return builder()
        .recordType(recordType)
        .customerAreaCode(customerAreaCode)
        .sectionCode(sectionCode)
        .subSectionCode(subSectionCode)
        .airportIdentifier(airportIdentifier)
        .airportIcaoRegion(airportIcaoRegion)
        .approachIdentifier(approachIdentifier)
        .taaSectorIdentifier(taaSectorIdentifier)
        .taaIafWaypointIdentifier(taaIafWaypointIdentifier)
        .taaIafWaypointIcaoRegion(taaIafWaypointIcaoRegion)
        .taaIafWaypointSectionCode(taaIafWaypointSectionCode)
        .taaIafWaypointSubSectionCode(taaIafWaypointSubSectionCode)
        .continuationRecordNumber(continuationRecordNumber)
        .magneticTrueIndicator(magneticTrueIndicator)
        .sectorBearingWaypointIdentifier(sectorBearingWaypointIdentifier)
        .sectorBearingWaypointIcaoRegion(sectorBearingWaypointIcaoRegion)
        .sectorBearingWaypointSectionCode(sectorBearingWaypointSectionCode)
        .sectorBearingWaypointSubSectionCode(sectorBearingWaypointSubSectionCode)
        .procedureDesignAircraftCategoryOrType(procedureDesignAircraftCategoryOrType)
        .routeTypeQualifier1(routeTypeQualifier1)
        .routeTypeQualifier2(routeTypeQualifier2)
        .fileRecordNumber(fileRecordNumber)
        .lastUpdatedCycle(lastUpdatedCycle)
        .sectors(sectors);
  }

  @Override
  public boolean equals(Object object) {
    if (this == object) {
      return true;
    }
    if (!(object instanceof ArincTaa that)) {
      return false;
    }
    return Objects.equals(recordType, that.recordType)
        && Objects.equals(customerAreaCode, that.customerAreaCode)
        && Objects.equals(sectionCode, that.sectionCode)
        && Objects.equals(subSectionCode, that.subSectionCode)
        && Objects.equals(airportIdentifier, that.airportIdentifier)
        && Objects.equals(airportIcaoRegion, that.airportIcaoRegion)
        && Objects.equals(approachIdentifier, that.approachIdentifier)
        && Objects.equals(taaSectorIdentifier, that.taaSectorIdentifier)
        && Objects.equals(taaIafWaypointIdentifier, that.taaIafWaypointIdentifier)
        && Objects.equals(taaIafWaypointIcaoRegion, that.taaIafWaypointIcaoRegion)
        && Objects.equals(taaIafWaypointSectionCode, that.taaIafWaypointSectionCode)
        && Objects.equals(taaIafWaypointSubSectionCode, that.taaIafWaypointSubSectionCode)
        && Objects.equals(continuationRecordNumber, that.continuationRecordNumber)
        && Objects.equals(magneticTrueIndicator, that.magneticTrueIndicator)
        && Objects.equals(sectorBearingWaypointIdentifier, that.sectorBearingWaypointIdentifier)
        && Objects.equals(sectorBearingWaypointIcaoRegion, that.sectorBearingWaypointIcaoRegion)
        && Objects.equals(sectorBearingWaypointSectionCode, that.sectorBearingWaypointSectionCode)
        && Objects.equals(sectorBearingWaypointSubSectionCode, that.sectorBearingWaypointSubSectionCode)
        && Objects.equals(procedureDesignAircraftCategoryOrType, that.procedureDesignAircraftCategoryOrType)
        && Objects.equals(routeTypeQualifier1, that.routeTypeQualifier1)
        && Objects.equals(routeTypeQualifier2, that.routeTypeQualifier2)
        && Objects.equals(fileRecordNumber, that.fileRecordNumber)
        && Objects.equals(lastUpdatedCycle, that.lastUpdatedCycle)
        && Objects.equals(sectors, that.sectors);
  }

  @Override
  public int hashCode() {
    return Objects.hash(recordType, customerAreaCode, sectionCode, subSectionCode, airportIdentifier, airportIcaoRegion, approachIdentifier, taaSectorIdentifier, taaIafWaypointIdentifier, taaIafWaypointIcaoRegion, taaIafWaypointSectionCode, taaIafWaypointSubSectionCode, continuationRecordNumber, magneticTrueIndicator, sectorBearingWaypointIdentifier, sectorBearingWaypointIcaoRegion, sectorBearingWaypointSectionCode, sectorBearingWaypointSubSectionCode, procedureDesignAircraftCategoryOrType, routeTypeQualifier1, routeTypeQualifier2, fileRecordNumber, lastUpdatedCycle, sectors);
  }

  @Override
  public String toString() {
    return "ArincTaa{" + airportIdentifier + ", " + approachIdentifier + ", " + taaSectorIdentifier + ", sectors=" + sectors + '}';
  }

  public static final class Builder {
    private RecordType recordType;
    private CustomerAreaCode customerAreaCode;
    private SectionCode sectionCode;
    private String subSectionCode;
    private String airportIdentifier;
    private String airportIcaoRegion;
    private String approachIdentifier;
    private String taaSectorIdentifier;
    private String taaIafWaypointIdentifier;
    private String taaIafWaypointIcaoRegion;
    private SectionCode taaIafWaypointSectionCode;
    private String taaIafWaypointSubSectionCode;
    private String continuationRecordNumber;
    private MagneticTrueIndicator magneticTrueIndicator;
    private String sectorBearingWaypointIdentifier;
    private String sectorBearingWaypointIcaoRegion;
    private SectionCode sectorBearingWaypointSectionCode;
    private String sectorBearingWaypointSubSectionCode;
    private ProcedureDesignAircraftCategoryOrType procedureDesignAircraftCategoryOrType;
    private String routeTypeQualifier1;
    private String routeTypeQualifier2;
    private Integer fileRecordNumber;
    private String lastUpdatedCycle;
    private List<ArincTaaSector> sectors = List.of();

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

    public Builder subSectionCode(String subSectionCode) {
      this.subSectionCode = subSectionCode;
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

    public Builder approachIdentifier(String approachIdentifier) {
      this.approachIdentifier = approachIdentifier;
      return this;
    }

    public Builder taaSectorIdentifier(String taaSectorIdentifier) {
      this.taaSectorIdentifier = taaSectorIdentifier;
      return this;
    }

    public Builder taaIafWaypointIdentifier(String taaIafWaypointIdentifier) {
      this.taaIafWaypointIdentifier = taaIafWaypointIdentifier;
      return this;
    }

    public Builder taaIafWaypointIcaoRegion(String taaIafWaypointIcaoRegion) {
      this.taaIafWaypointIcaoRegion = taaIafWaypointIcaoRegion;
      return this;
    }

    public Builder taaIafWaypointSectionCode(SectionCode taaIafWaypointSectionCode) {
      this.taaIafWaypointSectionCode = taaIafWaypointSectionCode;
      return this;
    }

    public Builder taaIafWaypointSubSectionCode(String taaIafWaypointSubSectionCode) {
      this.taaIafWaypointSubSectionCode = taaIafWaypointSubSectionCode;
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

    public Builder sectorBearingWaypointIdentifier(String sectorBearingWaypointIdentifier) {
      this.sectorBearingWaypointIdentifier = sectorBearingWaypointIdentifier;
      return this;
    }

    public Builder sectorBearingWaypointIcaoRegion(String sectorBearingWaypointIcaoRegion) {
      this.sectorBearingWaypointIcaoRegion = sectorBearingWaypointIcaoRegion;
      return this;
    }

    public Builder sectorBearingWaypointSectionCode(SectionCode sectorBearingWaypointSectionCode) {
      this.sectorBearingWaypointSectionCode = sectorBearingWaypointSectionCode;
      return this;
    }

    public Builder sectorBearingWaypointSubSectionCode(String sectorBearingWaypointSubSectionCode) {
      this.sectorBearingWaypointSubSectionCode = sectorBearingWaypointSubSectionCode;
      return this;
    }

    public Builder procedureDesignAircraftCategoryOrType(ProcedureDesignAircraftCategoryOrType procedureDesignAircraftCategoryOrType) {
      this.procedureDesignAircraftCategoryOrType = procedureDesignAircraftCategoryOrType;
      return this;
    }

    public Builder routeTypeQualifier1(String routeTypeQualifier1) {
      this.routeTypeQualifier1 = routeTypeQualifier1;
      return this;
    }

    public Builder routeTypeQualifier2(String routeTypeQualifier2) {
      this.routeTypeQualifier2 = routeTypeQualifier2;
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

    public Builder sectors(List<ArincTaaSector> sectors) {
      this.sectors = sectors;
      return this;
    }

    public ArincTaa build() {
      return new ArincTaa(this);
    }
  }
}
