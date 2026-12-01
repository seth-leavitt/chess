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
}
