package synchronisation;

import controllers.MainController;
import models.Plane;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class SemaphoreVersion implements AirportSynchronization {

    private final Semaphore runwaySemaphore;
    private final Semaphore gateSemaphore;
    private final List<Boolean> runways;
    private final List<Boolean> gates;
    private final List<Plane> arrivalQueue;
    private final List<Plane> departureQueue;
    private final BiConsumer<List<Boolean>, List<Boolean>> uiUpdater;
    private final BiConsumer<List<Plane>, List<Plane>> queueUpdater;
    private final Consumer<String> logger;
    private final MainController controller;

    public SemaphoreVersion(int numRunways, int numGates,
                            BiConsumer<List<Boolean>, List<Boolean>> uiUpdater,
                            BiConsumer<List<Plane>, List<Plane>> queueUpdater,
                            Consumer<String> logger,
                            MainController controller) {

        this.runwaySemaphore = new Semaphore(numRunways, true);
        this.gateSemaphore = new Semaphore(numGates, true);

        this.runways = new ArrayList<>();
        this.gates = new ArrayList<>();
        for (int i = 0; i < numRunways; i++) runways.add(false);
        for (int i = 0; i < numGates; i++) gates.add(false);

        this.arrivalQueue = new ArrayList<>();
        this.departureQueue = new ArrayList<>();

        this.uiUpdater = uiUpdater;
        this.queueUpdater = queueUpdater;
        this.logger = logger;
        this.controller = controller;
    }

    @Override
    public void landPlane(Plane plane) throws InterruptedException {
        logger.accept("Avion prêt pour atterrissage : " + plane.getName());

        // Ajouter au fil d’attente seulement si toutes les pistes ou portes sont occupées
        boolean inQueue = false;
        synchronized (runways) {
            synchronized (gates) {
                if (runways.stream().allMatch(Boolean::booleanValue) || gates.stream().allMatch(Boolean::booleanValue)) {
                    synchronized (arrivalQueue) {
                        arrivalQueue.add(plane);
                        queueUpdater.accept(new ArrayList<>(arrivalQueue), new ArrayList<>(departureQueue));
                    }
                    inQueue = true;
                    logger.accept("Avion ajouté au fil d'attente : " + plane.getName());
                }
            }
        }

        while (inQueue) {
            synchronized (arrivalQueue) {
                arrivalQueue.wait();
                synchronized (runways) {
                    synchronized (gates) {
                        if (runways.stream().anyMatch(b -> !b) && gates.stream().anyMatch(b -> !b)) {
                            arrivalQueue.remove(plane);
                            queueUpdater.accept(new ArrayList<>(arrivalQueue), new ArrayList<>(departureQueue));
                            inQueue = false;
                        }
                    }
                }
            }
        }

        // Piste
        runwaySemaphore.acquire();
        int runwayIndex;
        synchronized (runways) {
            runwayIndex = runways.indexOf(false);
            runways.set(runwayIndex, true);
            uiUpdater.accept(new ArrayList<>(runways), new ArrayList<>(gates));
        }
        logger.accept(plane.getName() + " utilise Piste " + runwayIndex);
        controller.delay();
        synchronized (runways) {
            int index = runways.indexOf(true);
            runways.set(index, false);
            uiUpdater.accept(new ArrayList<>(runways), new ArrayList<>(gates));
        }
        runwaySemaphore.release();

        // Porte (embarquement/débarquement)
        gateSemaphore.acquire();
        int gateIndex;
        synchronized (gates) {
            gateIndex = gates.indexOf(false);
            gates.set(gateIndex, true);
            uiUpdater.accept(new ArrayList<>(runways), new ArrayList<>(gates));
        }
        logger.accept(plane.getName() + " occupe Porte " + gateIndex + " pour débarquement");
        controller.delay();
        synchronized (gates) {
            int index = gates.indexOf(true);
            gates.set(index, false);
            uiUpdater.accept(new ArrayList<>(runways), new ArrayList<>(gates));
        }
        gateSemaphore.release();

        logger.accept("Avion arrivé : " + plane.getName());

        synchronized (arrivalQueue) {
            arrivalQueue.notifyAll();
        }
    }

    @Override
    public void departPlane(Plane plane) throws InterruptedException {
        logger.accept("Avion prêt pour départ : " + plane.getName());

        // Ajouter au fil d’attente seulement si toutes les pistes ou portes sont occupées
        boolean inQueue = false;
        synchronized (runways) {
            synchronized (gates) {
                if (runways.stream().allMatch(Boolean::booleanValue) || gates.stream().allMatch(Boolean::booleanValue)) {
                    synchronized (departureQueue) {
                        departureQueue.add(plane);
                        queueUpdater.accept(new ArrayList<>(arrivalQueue), new ArrayList<>(departureQueue));
                    }
                    inQueue = true;
                    logger.accept("Avion ajouté au fil d'attente départ : " + plane.getName());
                }
            }
        }

        while (inQueue) {
            synchronized (departureQueue) {
                departureQueue.wait();
                synchronized (runways) {
                    synchronized (gates) {
                        if (runways.stream().anyMatch(b -> !b) && gates.stream().anyMatch(b -> !b)) {
                            departureQueue.remove(plane);
                            queueUpdater.accept(new ArrayList<>(arrivalQueue), new ArrayList<>(departureQueue));
                            inQueue = false;
                        }
                    }
                }
            }
        }

        // Porte pour embarquement
        gateSemaphore.acquire();
        int gateIndex;
        synchronized (gates) {
            gateIndex = gates.indexOf(false);
            gates.set(gateIndex, true);
            uiUpdater.accept(new ArrayList<>(runways), new ArrayList<>(gates));
        }
        logger.accept(plane.getName() + " occupe Porte " + gateIndex  + " pour embarquement");
        controller.delay();
        synchronized (gates) {
            int index = gates.indexOf(true);
            gates.set(index, false);
            uiUpdater.accept(new ArrayList<>(runways), new ArrayList<>(gates));
        }
        gateSemaphore.release();

        // Piste pour décollage
        runwaySemaphore.acquire();
        int runwayIndex;
        synchronized (runways) {
            runwayIndex = runways.indexOf(false);
            runways.set(runwayIndex, true);
            uiUpdater.accept(new ArrayList<>(runways), new ArrayList<>(gates));
        }
        logger.accept(plane.getName() + " utilise Piste " + runwayIndex + " pour décollage");
        controller.delay();
        synchronized (runways) {
            int index = runways.indexOf(true);
            runways.set(index, false);
            uiUpdater.accept(new ArrayList<>(runways), new ArrayList<>(gates));
        }
        runwaySemaphore.release();

        logger.accept("Avion parti : " + plane.getName());

        synchronized (departureQueue) {
            departureQueue.notifyAll();
        }
    }

    @Override
    public void parkPlane(Plane plane) {
        // Stationnement si nécessaire
    }
}
