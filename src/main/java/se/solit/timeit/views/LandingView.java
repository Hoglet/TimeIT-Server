package se.solit.timeit.views;

import javax.servlet.http.HttpSession;

import javax.ws.rs.core.UriInfo;

public class LandingView extends BaseView
{

	public LandingView(UriInfo context, HttpSession session)
	{
		super("landing.ftl", null, context, session);
	}

}
