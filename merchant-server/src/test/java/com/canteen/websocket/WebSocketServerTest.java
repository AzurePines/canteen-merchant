package com.canteen.websocket;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import javax.websocket.RemoteEndpoint;
import javax.websocket.Session;
import java.io.IOException;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WebSocketServerTest {

    private final WebSocketServer server = new WebSocketServer();

    @AfterEach
    void tearDown() {
        server.onClose("t-ok");
        server.onClose("t-fail");
        server.onClose("t-closed");
    }

    @Test
    void sendToAllClient_shouldSkipClosedAndRemoveFailedSession() throws Exception {
        Session ok = mock(Session.class);
        RemoteEndpoint.Basic okRemote = mock(RemoteEndpoint.Basic.class);
        when(ok.isOpen()).thenReturn(true);
        when(ok.getBasicRemote()).thenReturn(okRemote);

        Session fail = mock(Session.class);
        RemoteEndpoint.Basic failRemote = mock(RemoteEndpoint.Basic.class);
        when(fail.isOpen()).thenReturn(true);
        when(fail.getBasicRemote()).thenReturn(failRemote);
        doThrow(new IOException("broken pipe")).when(failRemote).sendText(anyString());

        Session closed = mock(Session.class);
        when(closed.isOpen()).thenReturn(false);

        server.onOpen(ok, "t-ok");
        server.onOpen(fail, "t-fail");
        server.onOpen(closed, "t-closed");

        server.sendToAllClient("first");
        server.sendToAllClient("second");

        // 正常连接继续收到第二次推送
        verify(okRemote, times(2)).sendText(anyString());
        // 发送失败的连接被关闭并移除，后续不再推送
        verify(fail, times(1)).close();
        verify(failRemote, times(1)).sendText(anyString());
        // 已关闭的连接直接跳过
        verify(closed, never()).getBasicRemote();
    }
}
