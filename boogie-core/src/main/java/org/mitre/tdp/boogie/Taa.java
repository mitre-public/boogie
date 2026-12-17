package org.mitre.tdp.boogie;

import static java.util.Objects.requireNonNull;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.mitre.caasd.commons.Course;

/**
 * Terminal arrival area altitudes associated with an initial approach fix.
 */
public interface Taa {

  static Standard.Builder builder() {
    return new Standard.Builder();
  }

  static <T> Record<T> record(T datum, Taa delegate) {
    return new Record<>(datum, delegate);
  }

  String taaIafWaypointIdentifier();

  String taaSectorIdentifier();

  Optional<String> sectorBearingWaypointIdentifier();

  boolean trueBearings();

  List<? extends Sector> sectors();

  void accept(Visitor visitor);

  interface Visitor {

    void visit(Standard standard);

    void visit(Record<?> record);
  }

  final class Standard implements Taa {

    private final String taaIafWaypointIdentifier;
    private final String taaSectorIdentifier;
    private final String sectorBearingWaypointIdentifier;
    private final boolean trueBearings;
    private final List<Sector> sectors;

    private Standard(Builder builder) {
      this.taaIafWaypointIdentifier = requireNonNull(builder.taaIafWaypointIdentifier);
      this.taaSectorIdentifier = requireNonNull(builder.taaSectorIdentifier);
      this.sectorBearingWaypointIdentifier = builder.sectorBearingWaypointIdentifier;
      this.trueBearings = builder.trueBearings;
      this.sectors = List.copyOf(builder.sectors);
    }

    @Override
    public String taaIafWaypointIdentifier() {
      return taaIafWaypointIdentifier;
    }

    @Override
    public String taaSectorIdentifier() {
      return taaSectorIdentifier;
    }

    @Override
    public Optional<String> sectorBearingWaypointIdentifier() {
      return Optional.ofNullable(sectorBearingWaypointIdentifier);
    }

    @Override
    public boolean trueBearings() {
      return trueBearings;
    }

    @Override
    public List<Sector> sectors() {
      return sectors;
    }

    public Builder toBuilder() {
      return builder()
          .taaIafWaypointIdentifier(taaIafWaypointIdentifier)
          .taaSectorIdentifier(taaSectorIdentifier)
          .sectorBearingWaypointIdentifier(sectorBearingWaypointIdentifier)
          .trueBearings(trueBearings)
          .sectors(sectors);
    }

    @Override
    public void accept(Visitor visitor) {
      visitor.visit(this);
    }

    @Override
    public boolean equals(Object o) {
      return o instanceof Standard other
          && trueBearings == other.trueBearings
          && taaIafWaypointIdentifier.equals(other.taaIafWaypointIdentifier)
          && taaSectorIdentifier.equals(other.taaSectorIdentifier)
          && Objects.equals(sectorBearingWaypointIdentifier, other.sectorBearingWaypointIdentifier)
          && sectors.equals(other.sectors);
    }

    @Override
    public int hashCode() {
      return Objects.hash(taaIafWaypointIdentifier, taaSectorIdentifier, sectorBearingWaypointIdentifier, trueBearings, sectors);
    }

    public static final class Builder {

      private String taaIafWaypointIdentifier;
      private String taaSectorIdentifier;
      private String sectorBearingWaypointIdentifier;
      private boolean trueBearings;
      private List<? extends Sector> sectors = List.of();

      private Builder() {
      }

      public Builder taaIafWaypointIdentifier(String taaIafWaypointIdentifier) {
        this.taaIafWaypointIdentifier = taaIafWaypointIdentifier;
        return this;
      }

      public Builder taaSectorIdentifier(String taaSectorIdentifier) {
        this.taaSectorIdentifier = taaSectorIdentifier;
        return this;
      }

      public Builder sectorBearingWaypointIdentifier(String sectorBearingWaypointIdentifier) {
        this.sectorBearingWaypointIdentifier = sectorBearingWaypointIdentifier;
        return this;
      }

      public Builder trueBearings(boolean trueBearings) {
        this.trueBearings = trueBearings;
        return this;
      }

      public Builder sectors(List<? extends Sector> sectors) {
        this.sectors = sectors;
        return this;
      }

      public Standard build() {
        return new Standard(this);
      }
    }
  }

  final class Record<T> implements Taa {

    private final T datum;
    private final Taa delegate;

    private Record(T datum, Taa delegate) {
      this.datum = requireNonNull(datum);
      this.delegate = requireNonNull(delegate);
    }

    public T datum() {
      return datum;
    }

    @Override
    public String taaIafWaypointIdentifier() {
      return delegate.taaIafWaypointIdentifier();
    }

    @Override
    public String taaSectorIdentifier() {
      return delegate.taaSectorIdentifier();
    }

    @Override
    public Optional<String> sectorBearingWaypointIdentifier() {
      return delegate.sectorBearingWaypointIdentifier();
    }

    @Override
    public boolean trueBearings() {
      return delegate.trueBearings();
    }

    @Override
    public List<? extends Sector> sectors() {
      return delegate.sectors();
    }

    @Override
    public void accept(Visitor visitor) {
      visitor.visit(this);
    }

    @Override
    public boolean equals(Object o) {
      return o instanceof Record<?> other && datum.equals(other.datum) && delegate.equals(other.delegate);
    }

    @Override
    public int hashCode() {
      return Objects.hash(datum, delegate);
    }
  }

  /**
   * Bearings are true degrees, altitude is feet MSL, and radii are nautical miles.
   * Radius start/end are ordered inbound towards the TAA waypoint, outer radius first.
   */
  interface Sector {

    Course sectorBearingBegin();

    Course sectorBearingEnd();

    int sectorAltitude();

    int sectorRadiusStart();

    int sectorRadiusEnd();

    boolean procedureTurn();
  }

  record StandardSector(Course sectorBearingBegin, Course sectorBearingEnd, int sectorAltitude, int sectorRadiusStart,
                        int sectorRadiusEnd, boolean procedureTurn) implements Sector { }
}
