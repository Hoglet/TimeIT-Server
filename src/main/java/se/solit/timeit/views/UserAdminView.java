package se.solit.timeit.views;

import java.util.Collection;

import jakarta.persistence.EntityManagerFactory;
import jakarta.servlet.http.HttpSession;

import se.solit.timeit.dao.UserDAO;
import se.solit.timeit.entities.User;

import jakarta.ws.rs.core.UriInfo;

public class UserAdminView extends BaseView
{

	private final UserDAO	userManager;

	public UserAdminView(EntityManagerFactory emf, User user, UriInfo context, HttpSession session)
	{
		super("userAdmin.ftl", user, context, session);
		userManager = new UserDAO(emf);

	}

	public Collection<User> getUsers()
	{
		return userManager.getUsers();
	}

}
