package se.solit.timeit.views;

import jakarta.servlet.http.HttpSession;

import jakarta.ws.rs.core.UriInfo;

public class RecoverView extends BaseView
{

	public RecoverView(UriInfo context, HttpSession session)
	{
		super("recover.ftl", null, context, session);
	}

}
