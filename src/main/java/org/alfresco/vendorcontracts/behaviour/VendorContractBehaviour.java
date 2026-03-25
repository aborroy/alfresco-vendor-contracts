package org.alfresco.vendorcontracts.behaviour;

import org.alfresco.error.AlfrescoRuntimeException;
import org.alfresco.repo.node.NodeServicePolicies;
import org.alfresco.repo.policy.Behaviour.NotificationFrequency;
import org.alfresco.repo.policy.BehaviourFilter;
import org.alfresco.repo.policy.JavaBehaviour;
import org.alfresco.repo.policy.PolicyComponent;
import org.alfresco.service.cmr.repository.ChildAssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;
import org.alfresco.vendorcontracts.VendorContractsModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;
import java.util.Date;
import java.util.Map;

/**
 * Synchronous behaviour for {@code vc:vendorContract} nodes.
 *
 * <p>BEH-01 — Mandatory field validation: rejects any create or update that omits
 * {@code vc:vendorName}, {@code vc:expiryDate}, or {@code vc:responsibleDepartment}
 * by throwing {@link AlfrescoRuntimeException}, which forces a transaction rollback.
 *
 * <p>BEH-02 — Contract status derivation: derives and sets {@code vc:contractStatus}
 * automatically from {@code vc:expiryDate} and {@code vc:renewalFlag}:
 * <ul>
 *   <li>renewalFlag=true → RENEWED</li>
 *   <li>expiryDate before today &amp;&amp; renewalFlag=false → EXPIRED</li>
 *   <li>expiryDate today or later &amp;&amp; renewalFlag=false → ACTIVE</li>
 * </ul>
 * BEH-01 always runs before BEH-02 within the same callback — validation must pass
 * before status is written.
 *
 * <p>Uses {@link BehaviourFilter} to disable the behaviour while writing
 * {@code vc:contractStatus}, preventing recursive {@code onUpdateProperties} callbacks.
 */
public class VendorContractBehaviour
        implements NodeServicePolicies.OnCreateNodePolicy,
                   NodeServicePolicies.OnUpdatePropertiesPolicy {

    private static final Logger log = LoggerFactory.getLogger(VendorContractBehaviour.class);

    private PolicyComponent policyComponent;
    private NodeService     nodeService;
    private BehaviourFilter behaviourFilter;

    // -------------------------------------------------------------------------
    // Spring init
    // -------------------------------------------------------------------------

    public void init() {
        policyComponent.bindClassBehaviour(
                NodeServicePolicies.OnCreateNodePolicy.QNAME,
                VendorContractsModel.TYPE_VENDOR_CONTRACT,
                new JavaBehaviour(this, "onCreateNode", NotificationFrequency.EVERY_EVENT));

        policyComponent.bindClassBehaviour(
                NodeServicePolicies.OnUpdatePropertiesPolicy.QNAME,
                VendorContractsModel.TYPE_VENDOR_CONTRACT,
                new JavaBehaviour(this, "onUpdateProperties", NotificationFrequency.EVERY_EVENT));

        log.info("VendorContractBehaviour registered for type {}", VendorContractsModel.TYPE_VENDOR_CONTRACT);
    }

    // -------------------------------------------------------------------------
    // Policy callbacks
    // -------------------------------------------------------------------------

    @Override
    public void onCreateNode(ChildAssociationRef childAssocRef) {
        NodeRef nodeRef = childAssocRef.getChildRef();
        if (!nodeService.exists(nodeRef)) {
            return;
        }
        log.debug("onCreateNode fired for {}", nodeRef);
        validateAndDeriveStatus(nodeRef);
    }

    @Override
    public void onUpdateProperties(NodeRef nodeRef,
                                   Map<QName, Serializable> before,
                                   Map<QName, Serializable> after) {
        if (!nodeService.exists(nodeRef)) {
            return;
        }
        log.debug("onUpdateProperties fired for {}", nodeRef);
        validateAndDeriveStatus(nodeRef);
    }

    // -------------------------------------------------------------------------
    // BEH-01: Mandatory field validation
    // -------------------------------------------------------------------------

    private void validateAndDeriveStatus(NodeRef nodeRef) {
        // BEH-01 runs first — throws on missing mandatory fields to roll back transaction
        validateMandatoryFields(nodeRef);
        // BEH-02 runs second — safe to derive because validation has passed
        deriveContractStatus(nodeRef);
    }

    private void validateMandatoryFields(NodeRef nodeRef) {
        Map<QName, Serializable> props = nodeService.getProperties(nodeRef);

        String vendorName = (String) props.get(VendorContractsModel.PROP_VENDOR_NAME);
        if (vendorName == null || vendorName.isBlank()) {
            throw new AlfrescoRuntimeException(
                    "vendor-contracts.validation.vendorName.required: vc:vendorName must not be empty");
        }

        Date expiryDate = (Date) props.get(VendorContractsModel.PROP_EXPIRY_DATE);
        if (expiryDate == null) {
            throw new AlfrescoRuntimeException(
                    "vendor-contracts.validation.expiryDate.required: vc:expiryDate must not be null");
        }

        String department = (String) props.get(VendorContractsModel.PROP_RESPONSIBLE_DEPARTMENT);
        if (department == null || department.isBlank()) {
            throw new AlfrescoRuntimeException(
                    "vendor-contracts.validation.responsibleDepartment.required: vc:responsibleDepartment must not be empty");
        }
    }

    // -------------------------------------------------------------------------
    // BEH-02: Automatic contract status derivation
    // -------------------------------------------------------------------------

    private void deriveContractStatus(NodeRef nodeRef) {
        Map<QName, Serializable> props = nodeService.getProperties(nodeRef);

        Boolean renewalFlag = (Boolean) props.get(VendorContractsModel.PROP_RENEWAL_FLAG);
        Date    expiryDate  = (Date) props.get(VendorContractsModel.PROP_EXPIRY_DATE);

        String status;
        if (Boolean.TRUE.equals(renewalFlag)) {
            status = "RENEWED";
        } else if (expiryDate != null && expiryDate.before(new Date())) {
            status = "EXPIRED";
        } else {
            status = "ACTIVE";
        }

        log.debug("Derived contractStatus={} for {}", status, nodeRef);

        // Disable this behaviour while writing contractStatus to prevent a recursive
        // onUpdateProperties callback caused by the setProperty call below.
        behaviourFilter.disableBehaviour(nodeRef, VendorContractsModel.TYPE_VENDOR_CONTRACT);
        try {
            nodeService.setProperty(nodeRef, VendorContractsModel.PROP_CONTRACT_STATUS, status);
        } finally {
            behaviourFilter.enableBehaviour(nodeRef, VendorContractsModel.TYPE_VENDOR_CONTRACT);
        }
    }

    // -------------------------------------------------------------------------
    // Spring setters
    // -------------------------------------------------------------------------

    public void setPolicyComponent(PolicyComponent policyComponent) {
        this.policyComponent = policyComponent;
    }

    public void setNodeService(NodeService nodeService) {
        this.nodeService = nodeService;
    }

    public void setBehaviourFilter(BehaviourFilter behaviourFilter) {
        this.behaviourFilter = behaviourFilter;
    }
}
