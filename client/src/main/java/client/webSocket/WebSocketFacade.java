package client.webSocket;

import jakarta.websocket.*;

import java.io.IOException;
import java.net.URI;
import java.net.URL;

public class WebSocketFacade extends Endpoint {

    private Session session;

    public WebSocketFacade(int port) throws DeploymentException, IOException { // TODO: figure out what DeploymentException is representative of
        String url = "http://localhost:" + port;
        String webSocketURL = url.replace("http", "ws");
        URI webSocketURI = URI.create(webSocketURL + "/ws"); // we need this to open the connection

        WebSocketContainer container = ContainerProvider.getWebSocketContainer();

        this.session = container.connectToServer(this, webSocketURI);
    }

    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {
        session.addMessageHandler(String.class, this::handleMessage); // the message handler will take in any arbitrary message and will point it to handleMessage
    }


    private void handleMessage(String json) {
        //for now we can just print it out
        System.out.println("From websocket" + json.toString());
    }

}
