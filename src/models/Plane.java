package models;

import synchronisation.AirportSynchronization;

public class Plane extends Thread {
    private final AirportSynchronization airport;
    private final boolean isArrival;

    public Plane(String name, AirportSynchronization airport, boolean isArrival) {
        super(name);
        this.airport = airport;
        this.isArrival = isArrival;
    }

    @Override
    public void run() {
        try {
            if (isArrival) {
                airport.landPlane(this);
                airport.parkPlane(this);
            } else {
                airport.departPlane(this);
            }
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }
}

