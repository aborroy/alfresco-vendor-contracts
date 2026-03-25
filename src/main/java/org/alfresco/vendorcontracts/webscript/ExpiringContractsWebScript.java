package org.alfresco.vendorcontracts.webscript;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.service.cmr.search.ResultSet;
import org.alfresco.service.cmr.search.SearchParameters;
import org.alfresco.service.cmr.search.SearchService;
import org.alfresco.service.namespace.QName;
import org.alfresco.vendorcontracts.VendorContractsModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.extensions.webscripts.Cache;
import org.springframework.extensions.webscripts.DeclarativeWebScript;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptRequest;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * WS-01 — GET /vc/contracts/expiring
 *
 * <p>Returns all {@code vc:vendorContract} nodes whose {@code vc:expiryDate} falls
 * between today and today + {@code days} (default 30).  An optional {@code department}
 * parameter filters by {@code vc:responsibleDepartment}.
 *
 * <p>Query parameters:
 * <ul>
 *   <li>{@code days} — positive integer; defaults to 30</li>
 *   <li>{@code department} — optional; exact match on responsibleDepartment</li>
 * </ul>
 *
 * <p>Returns HTTP 400 if {@code days} is present but not a positive integer.
 */
public class ExpiringContractsWebScript extends DeclarativeWebScript {

    private static final Logger log = LoggerFactory.getLogger(ExpiringContractsWebScript.class);

    private static final int    DEFAULT_DAYS = 30;
    private static final String FTS_LANGUAGE = SearchService.LANGUAGE_FTS_ALFRESCO;

    private SearchService searchService;
    private NodeService   nodeService;

    // -------------------------------------------------------------------------
    // Web Script entry point
    // -------------------------------------------------------------------------

    @Override
    protected Map<String, Object> executeImpl(WebScriptRequest req, Status status, Cache cache) {
        int days = parseDays(req, status);
        if (days < 0) {
            return null; // status already set to 400
        }

        String department = req.getParameter("department");

        String query = buildQuery(days, department);
        log.debug("Expiring contracts query: {}", query);

        List<Map<String, Object>> contracts = executeSearch(query);
        log.debug("Returning {} expiring contracts (days={}, department={})",
                contracts.size(), days, department);

        Map<String, Object> model = new HashMap<>();
        model.put("contracts", contracts);
        return model;
    }

    // -------------------------------------------------------------------------
    // Parameter parsing
    // -------------------------------------------------------------------------

    private int parseDays(WebScriptRequest req, Status status) {
        String daysParam = req.getParameter("days");
        if (daysParam == null || daysParam.isBlank()) {
            return DEFAULT_DAYS;
        }
        try {
            int days = Integer.parseInt(daysParam.trim());
            if (days <= 0) {
                status.setCode(Status.STATUS_BAD_REQUEST,
                        "Parameter 'days' must be a positive integer, got: " + daysParam);
                return -1;
            }
            return days;
        } catch (NumberFormatException e) {
            status.setCode(Status.STATUS_BAD_REQUEST,
                    "Parameter 'days' must be a positive integer, got: " + daysParam);
            return -1;
        }
    }

    // -------------------------------------------------------------------------
    // Query building
    // -------------------------------------------------------------------------

    private String buildQuery(int days, String department) {
        LocalDate today  = LocalDate.now();
        LocalDate cutoff = today.plusDays(days);
        DateTimeFormatter fmt = DateTimeFormatter.ISO_LOCAL_DATE;

        // Date range: from today's midnight to the cutoff day's end-of-day.
        // Uses DEFAULT (Solr) consistency — required for date range queries.
        StringBuilder q = new StringBuilder();
        q.append("TYPE:\"vc:vendorContract\"");
        q.append(" AND @vc\\:expiryDate:[")
         .append(today.format(fmt)).append("T00:00:00")
         .append(" TO ")
         .append(cutoff.format(fmt)).append("T23:59:59]");

        if (department != null && !department.isBlank()) {
            // Use = prefix for IDENTIFIER mode — exact match, safe with both Solr and DB.
            q.append(" AND =@vc\\:responsibleDepartment:\"").append(department).append("\"");
        }

        return q.toString();
    }

    // -------------------------------------------------------------------------
    // Search execution
    // -------------------------------------------------------------------------

    private List<Map<String, Object>> executeSearch(String query) {
        SearchParameters sp = new SearchParameters();
        sp.addStore(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE);
        sp.setLanguage(FTS_LANGUAGE);
        sp.setQuery(query);
        sp.setMaxItems(1000);

        List<Map<String, Object>> results = new ArrayList<>();
        ResultSet rs = null;
        try {
            rs = searchService.query(sp);
            for (NodeRef nodeRef : rs.getNodeRefs()) {
                if (nodeService.exists(nodeRef)) {
                    results.add(toContractMap(nodeRef));
                }
            }
        } finally {
            if (rs != null) {
                rs.close();
            }
        }
        return results;
    }

    // -------------------------------------------------------------------------
    // Model mapping
    // -------------------------------------------------------------------------

    private Map<String, Object> toContractMap(NodeRef nodeRef) {
        Map<QName, Serializable> props = nodeService.getProperties(nodeRef);

        Map<String, Object> m = new HashMap<>();
        m.put("nodeRef",                nodeRef.toString());
        m.put("name",                   props.get(ContentModel.PROP_NAME));
        m.put("vendorName",             props.get(VendorContractsModel.PROP_VENDOR_NAME));
        m.put("expiryDate",             props.get(VendorContractsModel.PROP_EXPIRY_DATE));
        m.put("renewalFlag",            props.get(VendorContractsModel.PROP_RENEWAL_FLAG));
        m.put("responsibleDepartment",  props.get(VendorContractsModel.PROP_RESPONSIBLE_DEPARTMENT));
        m.put("contractValue",          props.get(VendorContractsModel.PROP_CONTRACT_VALUE));
        m.put("contractStatus",         props.get(VendorContractsModel.PROP_CONTRACT_STATUS));
        m.put("notes",                  props.get(VendorContractsModel.PROP_NOTES));
        return m;
    }

    // -------------------------------------------------------------------------
    // Spring setters
    // -------------------------------------------------------------------------

    public void setSearchService(SearchService searchService) {
        this.searchService = searchService;
    }

    public void setNodeService(NodeService nodeService) {
        this.nodeService = nodeService;
    }
}
