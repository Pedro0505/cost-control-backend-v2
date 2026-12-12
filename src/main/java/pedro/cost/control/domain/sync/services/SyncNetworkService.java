package pedro.cost.control.domain.sync.services;

import org.springframework.stereotype.Service;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
public class SyncNetworkService {

    private static final List<String> VIRTUAL_HINTS = List.of("virtual", "vmware", "vbox", "hyper-v", "vethernet", "wsl", "docker", "br-", "veth", "tailscale", "zerotier", "loopback");

    public List<String> localAddresses() {
        List<Candidate> candidates = new ArrayList<>();

        try {
            for (NetworkInterface networkInterface : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!networkInterface.isUp() || networkInterface.isLoopback() || networkInterface.isPointToPoint()) {
                    continue;
                }

                boolean virtual = networkInterface.isVirtual() || looksVirtual(networkInterface);

                for (InetAddress address : Collections.list(networkInterface.getInetAddresses())) {
                    if (address instanceof Inet4Address && address.isSiteLocalAddress()) {
                        candidates.add(new Candidate(address.getHostAddress(), virtual));
                    }
                }
            }
        } catch (SocketException e) {
            return List.of();
        }

        return candidates.stream()
                .sorted(Comparator.comparing(Candidate::virtual).thenComparing(candidate -> rank(candidate.address())))
                .map(Candidate::address)
                .distinct()
                .toList();
    }

    private boolean looksVirtual(NetworkInterface networkInterface) {
        String label = (networkInterface.getName() + " " + networkInterface.getDisplayName()).toLowerCase(Locale.ROOT);

        return VIRTUAL_HINTS.stream().anyMatch(label::contains);
    }

    private int rank(String address) {
        if (address.startsWith("192.168.")) return 0;
        if (address.startsWith("10.")) return 1;
        return 2;
    }

    private record Candidate(String address, boolean virtual) {
    }
}
