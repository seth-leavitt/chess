package server.websocket;

import io.javalin.http.Context;
import io.javalin.websocket.WsConnection;
import org.eclipse.jetty.websocket.api.Session;

import java.io.IOException;

public class WebSocketConnection implements Connection{
    private final Session session;

    public WebSocketConnection(Session session){
        this.session = session;
    }

    @Override
    public boolean isOpen() {
        return this.session.isOpen();
    }

    @Override
    public void send(String message) throws IOException {
        this.session.getRemote().sendString(message);
    }

    @Override
    public int hashCode() {
        return session.hashCode(); // I need to be able to compare sessions rather than the object itself
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }

        if (!(other instanceof WebSocketConnection connection)) {
            return false;
        }

        return session.equals(connection.session);
    }
}
