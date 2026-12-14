package com.becommerce.crm.integration.infrastructure;

import org.junit.jupiter.api.Test;

import java.net.InetAddress;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SafeHttpExecutorTest {

    private final SafeHttpExecutor executor = new SafeHttpExecutor(5, false);

    @Test
    void blocksInternalAddresses() throws Exception {
        for (String ip : new String[]{"127.0.0.1", "10.0.0.5", "192.168.1.1", "172.16.0.1", "169.254.169.254",
                "100.64.0.1", "0.0.0.0", "::1", "fd00::1"}) {
            assertThat(SafeHttpExecutor.isInternal(InetAddress.getByName(ip))).as(ip).isTrue();
        }
        assertThat(SafeHttpExecutor.isInternal(InetAddress.getByName("8.8.8.8"))).isFalse();
    }

    @Test
    void rejectsLocalhostAndOtherSchemes() {
        assertThatThrownBy(() -> executor.validate("http://127.0.0.1:8080/actuator"))
                .isInstanceOf(SafeHttpExecutor.BlockedTargetException.class);
        assertThatThrownBy(() -> executor.validate("file:///etc/passwd"))
                .isInstanceOf(SafeHttpExecutor.BlockedTargetException.class);
        assertThatThrownBy(() -> executor.validate("http://user:pass@8.8.8.8/"))
                .isInstanceOf(SafeHttpExecutor.BlockedTargetException.class);
    }

    @Test
    void allowsPublicIp() {
        assertThat(executor.validate("https://8.8.8.8/x").getHost()).isEqualTo("8.8.8.8");
    }
}
