package org.alfresco.vendorcontracts;

import org.alfresco.service.namespace.QName;

/**
 * QName constants for the vendor-contracts content model.
 * Namespace: http://www.example.com/model/vendorcontracts/1.0 (prefix: vc)
 */
public final class VendorContractsModel {

    public static final String NAMESPACE_VC = "http://www.example.com/model/vendorcontracts/1.0";

    public static final QName TYPE_VENDOR_CONTRACT =
            QName.createQName(NAMESPACE_VC, "vendorContract");

    public static final QName PROP_VENDOR_NAME =
            QName.createQName(NAMESPACE_VC, "vendorName");

    public static final QName PROP_EXPIRY_DATE =
            QName.createQName(NAMESPACE_VC, "expiryDate");

    public static final QName PROP_RENEWAL_FLAG =
            QName.createQName(NAMESPACE_VC, "renewalFlag");

    public static final QName PROP_RESPONSIBLE_DEPARTMENT =
            QName.createQName(NAMESPACE_VC, "responsibleDepartment");

    public static final QName PROP_CONTRACT_VALUE =
            QName.createQName(NAMESPACE_VC, "contractValue");

    public static final QName PROP_CONTRACT_STATUS =
            QName.createQName(NAMESPACE_VC, "contractStatus");

    public static final QName PROP_NOTES =
            QName.createQName(NAMESPACE_VC, "notes");

    private VendorContractsModel() {
        // constants class — do not instantiate
    }
}
