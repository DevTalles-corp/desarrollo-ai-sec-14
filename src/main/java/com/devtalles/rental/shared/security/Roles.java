package com.devtalles.rental.shared.security;

public final class Roles {

	public static final String ADMIN = "ADMIN";
	public static final String CUSTOMER = "CUSTOMER";
	public static final String ADMIN_AUTHORITY = "ROLE_" + ADMIN;
	public static final String CUSTOMER_AUTHORITY = "ROLE_" + CUSTOMER;

	private Roles() {
	}
}
