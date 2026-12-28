/*
 * Copyright (c) 2010-2026 Contributors to the openHAB project
 *
 * See the NOTICE file(s) distributed with this work for additional
 * information.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0
 *
 * SPDX-License-Identifier: EPL-2.0
 */
package org.openhab.binding.lutron.internal.grxprg;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.openhab.binding.lutron.internal.net.FakeTelnetServer;
import org.openhab.core.config.core.Configuration;
import org.openhab.core.library.types.DecimalType;
import org.openhab.core.thing.Bridge;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.thing.ThingStatusInfo;
import org.openhab.core.thing.ThingUID;
import org.openhab.core.thing.binding.ThingHandlerCallback;

/**
 * Tests for the connection handling of {@link PrgBridgeHandler} against a fake GRX-PRG on the loopback interface.
 *
 * @author Peter J Wojciechowski - Initial contribution
 */
@NonNullByDefault
@Timeout(value = 90, unit = TimeUnit.SECONDS)
public class PrgBridgeHandlerTest {
    private static final long WAIT_MS = TimeUnit.SECONDS.toMillis(FakeTelnetServer.WAIT_SECONDS);

    private final Bridge bridge = mock(Bridge.class);
    private final ThingHandlerCallback callback = mock(ThingHandlerCallback.class);
    private @NonNullByDefault({}) FakeTelnetServer server;
    private @NonNullByDefault({}) PrgBridgeHandler handler;

    @BeforeEach
    public void setUp() throws IOException {
        server = new FakeTelnetServer();
        when(bridge.getUID()).thenReturn(new ThingUID("lutron:prgbridge:test"));
        when(bridge.getStatusInfo()).thenReturn(new ThingStatusInfo(ThingStatus.UNKNOWN, ThingStatusDetail.NONE, null));
        when(bridge.getThings()).thenReturn(List.of());
        createHandler(1);
    }

    /** The handler reads its configuration when it is created and again when the Thing is updated. */
    private void createHandler(int retryPolling) {
        configure("127.0.0.1", "lutron", retryPolling);
        handler = new PrgBridgeHandler(bridge, server.port());
        handler.setCallback(callback);
    }

    @AfterEach
    public void tearDown() throws IOException {
        handler.dispose();
        server.close();
    }

    private void configure(String ipAddress, String userName, int retryPolling) {
        when(bridge.getConfiguration()).thenReturn(
                new Configuration(Map.of("ipAddress", ipAddress, "userName", userName, "retryPolling", retryPolling)));
    }

    private void sendCommand() {
        handler.handleCommand(new ChannelUID("lutron:prgbridge:test:schedule"), new DecimalType(1));
    }

    /**
     * Makes a command fail while the first attempt is under way but not connected yet, which schedules a retry. The
     * handler checks the bridge status at that point.
     */
    private void failACommandDuringTheFirstAttempt(ThingStatus laterStatus) {
        AtomicBoolean sent = new AtomicBoolean();
        when(bridge.getStatus()).thenAnswer(invocation -> {
            if (sent.compareAndSet(false, true)) {
                sendCommand();
                return ThingStatus.UNKNOWN;
            }
            return laterStatus;
        });
    }

    private void login(FakeTelnetServer.Connection prg, String answer) throws IOException {
        login(prg, "lutron", answer);
    }

    private void login(FakeTelnetServer.Connection prg, String userName, String answer) throws IOException {
        prg.send("login: ");
        assertEquals(userName, prg.expectLine());
        prg.send(answer + "\r\n");
    }

    private void verifyStatus(ThingStatus status) {
        verify(callback, timeout(WAIT_MS).atLeastOnce()).statusUpdated(eq(bridge),
                argThat(info -> info.getStatus() == status));
    }

    @Test
    public void failedLoginIsRetried() throws Exception {
        handler.initialize();
        login(server.accept(), "login incorrect");
        verifyStatus(ThingStatus.OFFLINE);

        login(server.accept(), "connection established");

        verifyStatus(ThingStatus.ONLINE);
    }

    @Test
    public void lostConnectionIsRetried() throws Exception {
        handler.initialize();
        FakeTelnetServer.Connection first = server.accept();
        login(first, "connection established");
        verifyStatus(ThingStatus.ONLINE);

        first.close();

        login(server.accept(), "connection established");
        verify(callback, timeout(WAIT_MS).atLeast(2)).statusUpdated(eq(bridge),
                argThat(info -> info.getStatus() == ThingStatus.ONLINE));
    }

    @Test
    public void connectionAttemptsDoNotOverlap() throws Exception {
        failACommandDuringTheFirstAttempt(ThingStatus.UNKNOWN);
        handler.initialize();
        FakeTelnetServer.Connection prg = server.accept();

        assertNull(server.pollAccept(2_000), "a second attempt started while the first was logging in");

        login(prg, "connection established");
        verifyStatus(ThingStatus.ONLINE);
        assertNull(server.pollAccept(2_000), "the postponed attempt replaced a working connection");
    }

    @Test
    public void configurationChangedDuringALoginIsUsedWithoutWaitingForARetry() throws Exception {
        createHandler(3_600);
        handler.initialize();
        server.accept(); // its login waits for a prompt that never comes

        configure("127.0.0.1", "changed", 3_600);
        handler.thingUpdated(bridge);

        login(server.accept(), "changed", "connection established");
        verifyStatus(ThingStatus.ONLINE);
    }

    @Test
    public void retryLeftFromBeforeALoginDoesNotReplaceTheConnection() throws Exception {
        createHandler(3);
        failACommandDuringTheFirstAttempt(ThingStatus.ONLINE);
        handler.initialize();
        login(server.accept(), "connection established");
        verifyStatus(ThingStatus.ONLINE);

        assertNull(server.pollAccept(5_000), "the retry replaced a working connection");
    }

    @Test
    public void resetRightAfterTheLoginIsRetriedEvenWithoutADelay() throws Exception {
        createHandler(0);
        handler.initialize();
        // The retry can be due before the attempt that processes the reset has ended
        login(server.accept(), "connection established\r\n~:Reseting Device... 1 OK");

        login(server.accept(), "connection established");

        verifyStatus(ThingStatus.ONLINE);
    }

    @Test
    public void addressSetAfterwardsIsUsed() throws Exception {
        configure("", "lutron", 1);
        handler = new PrgBridgeHandler(bridge, server.port());
        handler.setCallback(callback);
        handler.initialize();
        verify(callback).statusUpdated(eq(bridge),
                argThat(info -> info.getStatusDetail() == ThingStatusDetail.CONFIGURATION_ERROR));
        assertDoesNotThrow(this::sendCommand);

        configure("127.0.0.1", "lutron", 1);
        handler.thingUpdated(bridge);

        login(server.accept(), "connection established");
        verifyStatus(ThingStatus.ONLINE);
    }

    @Test
    public void reconfiguredBridgeIsNotReportedOnlineUntilItConnects() throws Exception {
        handler.initialize();
        login(server.accept(), "connection established");
        verifyStatus(ThingStatus.ONLINE);
        clearInvocations(callback);

        handler.thingUpdated(bridge);

        verify(callback).statusUpdated(eq(bridge), argThat(info -> info.getStatus() == ThingStatus.UNKNOWN));
        login(server.accept(), "connection established");
        verifyStatus(ThingStatus.ONLINE);
    }

    @Test
    public void commandDuringAReconfigurationDoesNotDelayTheConnection() throws Exception {
        handler.initialize();
        login(server.accept(), "connection established");
        verifyStatus(ThingStatus.ONLINE);
        doAnswer(invocation -> {
            sendCommand();
            return null;
        }).when(callback).statusUpdated(any(), argThat(info -> info.getStatus() == ThingStatus.UNKNOWN));

        configure("127.0.0.1", "lutron", 3_600); // the failed command would schedule the next attempt after this time
        handler.thingUpdated(bridge);

        server.accept();
    }

    @Test
    public void disposeCancelsAPendingRetry() throws Exception {
        handler.initialize();
        login(server.accept(), "login incorrect");
        verifyStatus(ThingStatus.OFFLINE);

        handler.dispose();

        assertNull(server.pollAccept(3_000), "the bridge reconnected after it was disposed");
    }

    @Test
    public void disposeBeforeTheFirstConnectionPreventsIt() throws Exception {
        handler.initialize();
        handler.dispose();

        assertNull(server.pollAccept(3_000), "the bridge connected after it was disposed");
    }

    @Test
    public void disposeDuringLoginEndsTheConnectionForGood() throws Exception {
        handler.initialize();
        FakeTelnetServer.Connection prg = server.accept(); // connected, but the interface never prompts
        clearInvocations(callback);

        assertTimeoutPreemptively(Duration.ofSeconds(5), handler::dispose);

        assertNull(prg.readLine(), "the connection was not closed");
        // The login gives up after 5 seconds and would then retry after 1 second
        assertNull(server.pollAccept(8_000), "the bridge reconnected after it was disposed");
        verify(callback, never()).statusUpdated(any(), any());
    }

    @Test
    public void attemptFromBeforeADisposeDoesNotDisturbTheNextConnection() throws Exception {
        handler.initialize();
        server.accept(); // its login waits for a prompt that never comes
        handler.dispose();
        handler.initialize();
        FakeTelnetServer.Connection second = server.accept();
        login(second, "connection established");
        verifyStatus(ThingStatus.ONLINE);
        clearInvocations(callback);

        assertNull(server.pollAccept(8_000), "the old attempt started a new connection");
        verify(callback, never()).statusUpdated(any(), argThat(info -> info.getStatus() == ThingStatus.OFFLINE));
    }
}
