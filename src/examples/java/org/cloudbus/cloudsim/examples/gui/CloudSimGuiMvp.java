package org.cloudbus.cloudsim.examples.gui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;

import org.cloudbus.cloudsim.Cloudlet;
import org.cloudbus.cloudsim.CloudletSchedulerTimeShared;
import org.cloudbus.cloudsim.Datacenter;
import org.cloudbus.cloudsim.DatacenterBroker;
import org.cloudbus.cloudsim.DatacenterCharacteristics;
import org.cloudbus.cloudsim.Host;
import org.cloudbus.cloudsim.Log;
import org.cloudbus.cloudsim.Pe;
import org.cloudbus.cloudsim.Storage;
import org.cloudbus.cloudsim.UtilizationModelFull;
import org.cloudbus.cloudsim.Vm;
import org.cloudbus.cloudsim.VmAllocationPolicySimple;
import org.cloudbus.cloudsim.VmSchedulerTimeShared;
import org.cloudbus.cloudsim.core.CloudSim;
import org.cloudbus.cloudsim.provisioners.BwProvisionerSimple;
import org.cloudbus.cloudsim.provisioners.PeProvisionerSimple;
import org.cloudbus.cloudsim.provisioners.RamProvisionerSimple;
import org.cloudbus.cloudsim.examples.CloudSimExample1;
import org.cloudbus.cloudsim.policies.VmAllocationPolicyCustom;

/**
 * Minimal Swing-based GUI (MVP) to create a small CloudSim infrastructure,
 * choose allocation policy and run a simulation. This is a starting point
 * to be extended for the full project requirements.
 */
public class CloudSimGuiMvp {

    private JFrame frame;
    private JTextArea outputArea;

    public static void main(String[] args) {
        javax.swing.SwingUtilities.invokeLater(() -> new CloudSimGuiMvp().createAndShowGui());
    }

    private void createAndShowGui() {
        frame = new JFrame("CloudSim MVP GUI");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setPreferredSize(new Dimension(800, 600));

        JPanel control = new JPanel();
        control.add(new JLabel("Hosts:"));
        JSpinner hostsSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 100, 1));
        control.add(hostsSpinner);

        control.add(new JLabel("VMs:"));
        JSpinner vmsSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 100, 1));
        control.add(vmsSpinner);

        JComboBox<String> policyBox = new JComboBox<>(
                new String[] { "VmAllocationPolicySimple", "VmAllocationPolicyCustom" });
        control.add(new JLabel("Allocation:"));
        control.add(policyBox);

        JButton runBtn = new JButton("Build and Run");
        control.add(runBtn);

        outputArea = new JTextArea();
        outputArea.setEditable(false);

        frame.getContentPane().add(control, BorderLayout.NORTH);
        frame.getContentPane().add(new JScrollPane(outputArea), BorderLayout.CENTER);

        runBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                int hosts = (Integer) hostsSpinner.getValue();
                int vms = (Integer) vmsSpinner.getValue();
                String policy = (String) policyBox.getSelectedItem();
                outputArea.setText("");
                runSimulation(hosts, vms, policy);
            }
        });

        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private void runSimulation(int hostsN, int vmsN, String policyName) {
        // run in background thread so UI stays responsive
        new Thread(() -> {
            try {
                Log.disable(); // avoid duplicate console logs
                output("Initializing CloudSim...");
                int num_user = 1;
                Calendar calendar = Calendar.getInstance();
                boolean trace_flag = false;
                CloudSim.init(num_user, calendar, trace_flag);

                output("Creating datacenter with " + hostsN + " host(s)");
                Datacenter dc = createDatacenter("Datacenter_0", hostsN, policyName);
                output("Datacenter created: " + dc.getName());

                output("Creating broker");
                DatacenterBroker broker = createBroker();
                int brokerId = broker.getId();

                output("Creating " + vmsN + " VM(s)");
                List<Vm> vmlist = new ArrayList<>();
                for (int i = 0; i < vmsN; i++) {
                    Vm vm = new Vm(i, brokerId, 1000, 1, 512, 1000, 10000, "Xen", new CloudletSchedulerTimeShared());
                    vmlist.add(vm);
                }
                broker.submitVmList(vmlist);

                output("Creating one Cloudlet per VM");
                List<Cloudlet> cloudletList = new ArrayList<>();
                UtilizationModelFull um = new UtilizationModelFull();
                for (int i = 0; i < vmsN; i++) {
                    Cloudlet cl = new Cloudlet(i, 400000, 1, 300, 300, um, um, um);
                    cl.setUserId(brokerId);
                    cl.setVmId(i);
                    cloudletList.add(cl);
                }
                broker.submitCloudletList(cloudletList);

                output("Starting simulation...");
                CloudSim.startSimulation();
                CloudSim.stopSimulation();

                List<Cloudlet> newList = broker.getCloudletReceivedList();
                output("Simulation finished. Results:\n");
                printCloudletList(newList);
            } catch (Exception ex) {
                ex.printStackTrace();
                output("Error: " + ex.getMessage());
            }
        }).start();
    }

    private Datacenter createDatacenter(String name, int hostsN, String policyName) throws Exception {
        List<Host> hostList = new ArrayList<Host>();

        for (int h = 0; h < hostsN; h++) {
            List<Pe> peList = new ArrayList<Pe>();
            peList.add(new Pe(0, new PeProvisionerSimple(1000)));
            int hostId = h;
            int ram = 2048;
            long storage = 1000000;
            int bw = 10000;
            hostList.add(new Host(hostId, new RamProvisionerSimple(ram), new BwProvisionerSimple(bw), storage, peList,
                    new VmSchedulerTimeShared(peList)));
        }

        String arch = "x86";
        String os = "Linux";
        String vmm = "Xen";
        double time_zone = 10.0;
        double cost = 3.0;
        double costPerMem = 0.05;
        double costPerStorage = 0.001;
        double costPerBw = 0.0;

        LinkedList<Storage> storageList = new LinkedList<Storage>();
        DatacenterCharacteristics characteristics = new DatacenterCharacteristics(arch, os, vmm, hostList, time_zone,
                cost, costPerMem, costPerStorage, costPerBw);

        Datacenter datacenter = null;
        if ("VmAllocationPolicyCustom".equals(policyName)) {
            datacenter = new Datacenter(name, characteristics, new VmAllocationPolicyCustom(hostList), storageList, 0);
        } else {
            datacenter = new Datacenter(name, characteristics, new VmAllocationPolicySimple(hostList), storageList, 0);
        }

        return datacenter;
    }

    private DatacenterBroker createBroker() throws Exception {
        DatacenterBroker broker = new DatacenterBroker("Broker");
        return broker;
    }

    private void printCloudletList(List<Cloudlet> list) {
        DecimalFormat dft = new DecimalFormat("###.##");
        for (Cloudlet cloudlet : list) {
            String line = String.format("Cloudlet %d status=%d dc=%d vm=%d time=%s start=%s finish=%s\n",
                    cloudlet.getCloudletId(), cloudlet.getCloudletStatus(), cloudlet.getResourceId(),
                    cloudlet.getVmId(), dft.format(cloudlet.getActualCPUTime()),
                    dft.format(cloudlet.getExecStartTime()), dft.format(cloudlet.getFinishTime()));
            output(line);
        }
    }

    private void output(String s) {
        javax.swing.SwingUtilities.invokeLater(() -> outputArea.append(s + "\n"));
    }
}
