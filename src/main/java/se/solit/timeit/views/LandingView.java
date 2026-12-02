package se.solit.timeit.views;

import jakarta.servlet.http.HttpSession;

import jakarta.ws.rs.core.UriInfo;

public class LandingView extends BaseView
{

	public LandingView(UriInfo context, HttpSession session)
	{
		super("landing.ftl", null, context, session);
	}

}
