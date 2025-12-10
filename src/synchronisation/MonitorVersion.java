package synchronisation;

import controllers.MainController;
import models.Plane;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class MonitorVersion implements AirportSynchronization {

    private final Object runwayLock = new Object();
    private final Object gateLock = new Object();
    private final List<Boolean> runways;
    private final List<Boolean> gates;
    private final List<Plane> arrivalQueue;
    private final List<Plane> departureQueue;
    private final BiConsumer<List<Boolean>, List<Boolean>> uiUpdater;
    private final BiConsumer<List<Plane>, List<Plane>> queueUpdater;
    private final Consumer<String> logger;
    private final MainController controller;

    public MonitorVersion(int numRunways, int numGates,
                          BiConsumer<List<Boolean>, List<Boolean>> uiUpdater,
                          BiConsumer<List<Plane>, List<Plane>> queueUpdater,
                          Consumer<String> logger,
                          MainController controller) {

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

        boolean inQueue = false;

        // Vérifier si piste ou porte sont occupées et ajouter au fil d’attente si nécessaire
        synchronized (runways) {
            synchronized (gates) {
                if (runways.stream().allMatch(b -> b) || gates.stream().allMatch(b -> b)) {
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
        int runwayIndex;
        synchronized (runwayLock) {
            if (runways.stream().allMatch(b -> b)) {
                // Piste occupée => ajouter au fil d’attente
                synchronized (arrivalQueue) {
                    if (!arrivalQueue.contains(plane)) {
                        arrivalQueue.add(plane);
                        queueUpdater.accept(new ArrayList<>(arrivalQueue), new ArrayList<>(departureQueue));
                        inQueue = true;
                        logger.accept("Avion ajouté au fil d'attente car piste occupée : " + plane.getName());
                    }
                }
            }
            while (inQueue) {
                synchronized (arrivalQueue) {
                    arrivalQueue.wait();
                    if (runways.stream().anyMatch(b -> !b)) {
                        arrivalQueue.remove(plane);
                        queueUpdater.accept(new ArrayList<>(arrivalQueue), new ArrayList<>(departureQueue));
                        inQueue = false;
                    }
                }
            }

            runwayIndex = runways.indexOf(false);
            runways.set(runwayIndex, true);
            uiUpdater.accept(new ArrayList<>(runways), new ArrayList<>(gates));
            logger.accept(plane.getName() + " utilise Piste " + runwayIndex + " pour atterrissage");
            controller.delay();
            runways.set(runwayIndex, false);
            uiUpdater.accept(new ArrayList<>(runways), new ArrayList<>(gates));
        }

        // Porte pour débarquement
        int gateIndex;
        synchronized (gateLock) {
            if (gates.stream().allMatch(b -> b)) {
                // Porte occupée => ajouter au fil d’attente
                synchronized (arrivalQueue) {
                    if (!arrivalQueue.contains(plane)) {
                        arrivalQueue.add(plane);
                        queueUpdater.accept(new ArrayList<>(arrivalQueue), new ArrayList<>(departureQueue));
                        inQueue = true;
                        logger.accept("Avion ajouté au fil d'attente car porte occupée : " + plane.getName());
                    }
                }
            }
            while (inQueue) {
                synchronized (arrivalQueue) {
                    arrivalQueue.wait();
                    if (gates.stream().anyMatch(b -> !b)) {
                        arrivalQueue.remove(plane);
                        queueUpdater.accept(new ArrayList<>(arrivalQueue), new ArrayList<>(departureQueue));
                        inQueue = false;
                    }
                }
            }

            gateIndex = gates.indexOf(false);
            gates.set(gateIndex, true);
            uiUpdater.accept(new ArrayList<>(runways), new ArrayList<>(gates));
            logger.accept(plane.getName() + " occupe Porte " + gateIndex + " pour débarquement");
            controller.delay();
            gates.set(gateIndex, false);
            uiUpdater.accept(new ArrayList<>(runways), new ArrayList<>(gates));
        }

        logger.accept("Avion arrivé : " + plane.getName());

        synchronized (arrivalQueue) {
            arrivalQueue.notifyAll();
        }
        synchronized (departureQueue) {
            departureQueue.notifyAll();
        }
    }

    @Override
    public void departPlane(Plane plane) throws InterruptedException {
        logger.accept("Avion prêt pour départ : " + plane.getName());

        boolean inQueue = false;

        // Vérifier si piste ou porte sont occupées et ajouter au fil d’attente si nécessaire
        synchronized (runways) {
            synchronized (gates) {
                if (runways.stream().allMatch(b -> b) || gates.stream().allMatch(b -> b)) {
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
                synchronized (arrivalQueue) {
                    synchronized (runways) {
                        synchronized (gates) {
                            // Priorité aux arrivées
                            if (arrivalQueue.isEmpty() &&
                                    runways.stream().anyMatch(b -> !b) &&
                                    gates.stream().anyMatch(b -> !b)) {
                                departureQueue.remove(plane);
                                queueUpdater.accept(new ArrayList<>(arrivalQueue), new ArrayList<>(departureQueue));
                                inQueue = false;
                            }
                        }
                    }
                }
            }
        }

        // Porte pour embarquement
        int gateIndex;
        synchronized (gateLock) {
            if (gates.stream().allMatch(b -> b)) {
                synchronized (departureQueue) {
                    if (!departureQueue.contains(plane)) {
                        departureQueue.add(plane);
                        queueUpdater.accept(new ArrayList<>(arrivalQueue), new ArrayList<>(departureQueue));
                        inQueue = true;
                        logger.accept("Avion ajouté au fil d'attente départ car porte occupée : " + plane.getName());
                    }
                }
            }
            while (inQueue) {
                synchronized (departureQueue) {
                    departureQueue.wait();
                    if (gates.stream().anyMatch(b -> !b)) {
                        departureQueue.remove(plane);
                        queueUpdater.accept(new ArrayList<>(arrivalQueue), new ArrayList<>(departureQueue));
                        inQueue = false;
                    }
                }
            }

            gateIndex = gates.indexOf(false);
            gates.set(gateIndex, true);
            uiUpdater.accept(new ArrayList<>(runways), new ArrayList<>(gates));
            logger.accept(plane.getName() + " occupe Porte " + gateIndex + " pour embarquement");
            controller.delay();
            gates.set(gateIndex, false);
            uiUpdater.accept(new ArrayList<>(runways), new ArrayList<>(gates));
        }

        // Piste pour décollage
        int runwayIndex;
        synchronized (runwayLock) {
            if (runways.stream().allMatch(b -> b)) {
                synchronized (departureQueue) {
                    if (!departureQueue.contains(plane)) {
                        departureQueue.add(plane);
                        queueUpdater.accept(new ArrayList<>(arrivalQueue), new ArrayList<>(departureQueue));
                        inQueue = true;
                        logger.accept("Avion ajouté au fil d'attente départ car piste occupée : " + plane.getName());
                    }
                }
            }
            while (inQueue) {
                synchronized (departureQueue) {
                    departureQueue.wait();
                    if (runways.stream().anyMatch(b -> !b)) {
                        departureQueue.remove(plane);
                        queueUpdater.accept(new ArrayList<>(arrivalQueue), new ArrayList<>(departureQueue));
                        inQueue = false;
                    }
                }
            }

            runwayIndex = runways.indexOf(false);
            runways.set(runwayIndex, true);
            uiUpdater.accept(new ArrayList<>(runways), new ArrayList<>(gates));
            logger.accept(plane.getName() + " utilise Piste " + runwayIndex + " pour décollage");
            controller.delay();
            runways.set(runwayIndex, false);
            uiUpdater.accept(new ArrayList<>(runways), new ArrayList<>(gates));
        }

        logger.accept("Avion parti : " + plane.getName());

        synchronized (departureQueue) {
            departureQueue.notifyAll();
        }
        synchronized (arrivalQueue) {
            arrivalQueue.notifyAll();
        }
    }

    @Override
    public void parkPlane(Plane plane) {
        // Stationnement si nécessaire
    }
}
