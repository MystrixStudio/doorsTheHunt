package com.mystrixstudio.doorsthehunt.door;

public enum DoorState {
    CLOSED,
    OPENING,
    OPEN,
    CLOSING;

    public boolean isOpenSide() {
        return this == OPEN || this == OPENING;
    }
}
