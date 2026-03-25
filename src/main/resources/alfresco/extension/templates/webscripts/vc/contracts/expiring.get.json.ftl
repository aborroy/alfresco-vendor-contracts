<#-- GET /vc/contracts/expiring — response template -->
[
<#list contracts as c>
  {
    "nodeRef": ${c.nodeRef?json_string},
    "name": ${(c.name!"")?json_string},
    "vendorName": ${(c.vendorName!"")?json_string},
    "expiryDate": <#if c.expiryDate??>"${c.expiryDate?string["yyyy-MM-dd"]}"<#else>null</#if>,
    "renewalFlag": ${(c.renewalFlag!false)?c},
    "responsibleDepartment": ${(c.responsibleDepartment!"")?json_string},
    "contractValue": <#if c.contractValue??>${c.contractValue?c}<#else>null</#if>,
    "contractStatus": ${(c.contractStatus!"")?json_string},
    "notes": ${(c.notes!"")?json_string}
  }<#sep>,</#sep>
</#list>
]
