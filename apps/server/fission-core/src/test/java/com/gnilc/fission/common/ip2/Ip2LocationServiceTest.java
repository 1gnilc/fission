package com.gnilc.fission.common.ip2;

import com.ip2location.IP2Location;
import com.ip2location.IPResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.IOException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** IP2Location 查询与当前请求 IP 解析合同测试。 */
class Ip2LocationServiceTest {
    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void getLocationUsesTheFirstValidForwardedAddressFromTheCurrentRequest() throws Exception {
        IP2Location database = mock(IP2Location.class);
        IPResult location = location("NG", "Lagos", "Ikeja");
        when(database.IPQuery("203.0.113.7")).thenReturn(location);
        Ip2LocationService service = new Ip2LocationService(database);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "invalid, 203.0.113.7, 198.51.100.2");
        request.addHeader("X-Real-IP", "198.51.100.9");
        request.setRemoteAddr("192.0.2.1");
        setCurrentRequest(request);

        assertThat(service.getLocation()).isEqualTo(
                new Ip2LocationResult("203.0.113.7", "NG", "Lagos", "Ikeja"));
        assertThat(service.getRequestIp()).isEqualTo("203.0.113.7");
    }

    @Test
    void explicitRegionQueriesDoNotRequireARequest() throws Exception {
        IP2Location database = mock(IP2Location.class);
        IPResult location = location("NG", "Lagos", "Ikeja");
        when(database.IPQuery("203.0.113.7")).thenReturn(location);
        Ip2LocationService service = new Ip2LocationService(database);

        assertThat(service.getRegion("203.0.113.7")).isEqualTo("Lagos");
    }

    @Test
    void knownPublicIpv4AddressResolvesToItsDatabaseLocation() throws Exception {
        IP2Location database = mock(IP2Location.class);
        IPResult location = location("US", "California", "Los Angeles");
        when(database.IPQuery("154.41.80.224")).thenReturn(location);
        Ip2LocationService service = new Ip2LocationService(database);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("154.41.80.224");
        setCurrentRequest(request);

        assertThat(service.getLocation()).isEqualTo(
                new Ip2LocationResult(
                        "154.41.80.224", "US", "California", "Los Angeles"));
        verify(database).IPQuery("154.41.80.224");
    }

    @Test
    void getRegionWithoutAnAddressUsesTheCurrentRequest() throws Exception {
        IP2Location database = mock(IP2Location.class);
        IPResult location = location("NG", "Abuja", "Abuja");
        when(database.IPQuery("2001:db8::1")).thenReturn(location);
        Ip2LocationService service = new Ip2LocationService(database);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("2001:db8::1");
        setCurrentRequest(request);

        assertThat(service.getRegion()).isEqualTo("Abuja");
    }

    @Test
    void invalidOrMissingRequestAddressesReturnUnknownValues() {
        Ip2LocationService service = new Ip2LocationService((IP2Location) null);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("example.com");
        setCurrentRequest(request);

        assertThat(service.getLocation()).isEqualTo(unknownLocation());
        assertThat(service.getRegion()).isEqualTo(Ip2LocationResult.UNKNOWN);

        RequestContextHolder.resetRequestAttributes();
        assertThat(service.getRequestIp()).isEqualTo(Ip2LocationResult.UNKNOWN);
        assertThat(service.getRegion("example.com")).isEqualTo(Ip2LocationResult.UNKNOWN);
    }

    @Test
    void unsuccessfulLocationLookupsReturnUnknownLocationForTheValidAddress() throws Exception {
        IP2Location database = mock(IP2Location.class);
        IPResult location = mock(IPResult.class);
        when(location.getStatus()).thenReturn("INVALID_IP_ADDRESS");
        when(database.IPQuery("203.0.113.7")).thenReturn(location);
        Ip2LocationService service = new Ip2LocationService(database);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.7");
        setCurrentRequest(request);

        assertThat(service.getLocation()).isEqualTo(
                new Ip2LocationResult("203.0.113.7", "unknown", "unknown", "unknown"));
    }

    @Test
    void fallsBackWhenConfiguredDatabaseIsUnreadable(@TempDir Path tempDirectory) {
        Ip2LocationProperties properties = new Ip2LocationProperties();
        properties.setDatabase(tempDirectory.resolve("missing.bin"));

        Ip2LocationService service = new Ip2LocationService(properties);
        assertThat(service.getLocation()).isEqualTo(unknownLocation());
    }

    @Test
    void lookupFailuresReturnUnknownLocationAndTheDatabaseCanBeClosed() throws Exception {
        IP2Location database = mock(IP2Location.class);
        when(database.IPQuery("203.0.113.7")).thenThrow(new IOException("lookup failed"));
        Ip2LocationService service = new Ip2LocationService(database);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.7");
        setCurrentRequest(request);

        assertThat(service.getLocation()).isEqualTo(
                new Ip2LocationResult("203.0.113.7", "unknown", "unknown", "unknown"));

        service.close();
        verify(database).Close();
    }

    private IPResult location(String countryCode, String region, String city) {
        IPResult location = mock(IPResult.class);
        when(location.getStatus()).thenReturn("OK");
        when(location.getCountryShort()).thenReturn(countryCode);
        when(location.getRegion()).thenReturn(region);
        when(location.getCity()).thenReturn(city);
        return location;
    }

    private Ip2LocationResult unknownLocation() {
        return new Ip2LocationResult("unknown", "unknown", "unknown", "unknown");
    }

    private void setCurrentRequest(MockHttpServletRequest request) {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
}
