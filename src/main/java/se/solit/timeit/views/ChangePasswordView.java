package se.solit.timeit.views;

import jakarta.servlet.http.HttpSession;

import se.solit.timeit.entities.User;

import jakarta.ws.rs.core.UriInfo;

public class ChangePasswordView extends BaseView
{
	private final String	temporaryKey;

	public ChangePasswordView(User user, String temporaryKey, UriInfo context,
			HttpSession session)
	{
		super("passwordChange.ftl", user, context, session);
		this.temporaryKey = temporaryKey;
	}

	public User getUser()
	{
		return user;
	}

	public String getTemporaryKey()
	{
		return temporaryKey;
	}

}
