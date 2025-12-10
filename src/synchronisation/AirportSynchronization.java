package synchronisation;

import models.Plane;

public interface AirportSynchronization {
    void landPlane(Plane plane) throws InterruptedException;
    void parkPlane(Plane plane) throws InterruptedException;
    void departPlane(Plane plane) throws InterruptedException;
}
