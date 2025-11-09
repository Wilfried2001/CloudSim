package org.cloudbus.cloudsim.policies;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.cloudbus.cloudsim.Host;
import org.cloudbus.cloudsim.Vm;
import org.cloudbus.cloudsim.VmAllocationPolicy;

/**
 * A simple custom VM allocation policy that places a VM on the host with the
 * most available MIPS (sum of free MIPS across PEs). This is intentionally
 * simple for the project MVP and can be extended to consider power, memory,
 * bandwidth or bin-packing heuristics.
 */
public class VmAllocationPolicyCustom extends VmAllocationPolicy {

    private Map<String, Host> vmTable;
    private Map<String, Double> usedMips;

    public VmAllocationPolicyCustom(List<? extends Host> list) {
        super(list);
        vmTable = new HashMap<String, Host>();
        usedMips = new HashMap<String, Double>();
    }

    @Override
    public boolean allocateHostForVm(Vm vm) {
        // choose host with largest available MIPS
        double bestAvail = Double.NEGATIVE_INFINITY;
        Host bestHost = null;

        for (Host host : getHostList()) {
            double avail = getHostAvailableMips(host);
            if (avail > bestAvail) {
                bestAvail = avail;
                bestHost = host;
            }
        }

        if (bestHost == null) {
            return false;
        }

        boolean created = bestHost.vmCreate(vm);
        if (created) {
            vmTable.put(vm.getUid(), bestHost);
            // approximate used mips by vm MIPS * number of PEs
            double used = vm.getMips() * vm.getNumberOfPes();
            usedMips.put(vm.getUid(), used);
            return true;
        }
        return false;
    }

    @Override
    public boolean allocateHostForVm(Vm vm, Host host) {
        if (host.vmCreate(vm)) {
            vmTable.put(vm.getUid(), host);
            double used = vm.getMips() * vm.getNumberOfPes();
            usedMips.put(vm.getUid(), used);
            return true;
        }
        return false;
    }

    @Override
    public List<Map<String, Object>> optimizeAllocation(List<? extends Vm> vmList) {
        // Not implemented for MVP
        return null;
    }

    @Override
    public void deallocateHostForVm(Vm vm) {
        Host host = vmTable.remove(vm.getUid());
        usedMips.remove(vm.getUid());
        if (host != null) {
            host.vmDestroy(vm);
        }
    }

    @Override
    public Host getHost(Vm vm) {
        return vmTable.get(vm.getUid());
    }

    @Override
    public Host getHost(int vmId, int userId) {
        return vmTable.get(Vm.getUid(userId, vmId));
    }

    private double getHostAvailableMips(Host host) {
        // approximate available MIPS as sum of peMips - current utilization
        double total = 0.0;
        try {
            int pes = host.getPeList().size();
            for (int i = 0; i < pes; i++) {
                total += host.getPeList().get(i).getMips();
            }
        } catch (Exception e) {
            total = 0.0;
        }

        // subtract used by VMs already allocated to this host
        for (Map.Entry<String, Host> e : vmTable.entrySet()) {
            if (e.getValue().equals(host)) {
                Double u = usedMips.get(e.getKey());
                if (u != null) {
                    total -= u;
                }
            }
        }

        return total;
    }
}
