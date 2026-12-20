package com.mobabsorb.client;

import java.util.ArrayList;
import java.util.List;

/** Данные на стороне клиента (список поглощённых мобов приходит с сервера). */
public final class ClientState {
    public static volatile List<String> absorbed = new ArrayList<>();

    private ClientState() {
    }
}
