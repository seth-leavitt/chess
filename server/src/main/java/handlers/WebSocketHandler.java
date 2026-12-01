package handlers;

import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsMessageContext;

public class WebSocketHandler {

    public void connect(){

    }

    public void onConnect(WsConnectContext context) {
        System.out.println("WebSocket connection opened");
    }

    public void onMessage(WsMessageContext context) {
        String message = context.message();

        System.out.println("Received: " + message);
        context.send("Server received your message");
    }

    public void onClose(WsCloseContext context) {
        System.out.println("Websocket connection closed");
    }
}