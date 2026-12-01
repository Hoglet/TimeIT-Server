package se.solit.timeit.views;

import javax.servlet.http.HttpSession;

import javax.ws.rs.core.UriInfo;

public class RecoverView extends BaseView
{

	public RecoverView(UriInfo context, HttpSession session)
	{
		super("recover.ftl", null, context, session);
	}

}
