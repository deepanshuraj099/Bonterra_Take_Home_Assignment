package com.communitybridge.security;

/** The trusted caller for one tool call. Built on the server from the launcher identity, never from tool arguments. */
public record CallerPrincipal(String staffId, String organizationId, Role role) {
}
