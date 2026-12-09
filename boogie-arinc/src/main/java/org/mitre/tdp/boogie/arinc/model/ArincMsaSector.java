package org.mitre.tdp.boogie.arinc.model;

import java.io.Serializable;

import org.mitre.tdp.boogie.Msa;

/**
 * One MSA sector. Bearings divide the sectors clockwise in degrees to the center fix;
 * 180/180 denotes a full circle. Altitude is feet MSL and radius is nautical miles.
 */
public record ArincMsaSector(
    int sectorBearingBegin,
    int sectorBearingEnd,
    int sectorAltitude,
    int sectorRadius
) implements Msa.Sector, Serializable {
}
