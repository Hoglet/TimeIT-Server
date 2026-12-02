package se.solit.timeit.views;

import java.util.Collection;

import jakarta.persistence.EntityManagerFactory;
import jakarta.servlet.http.HttpSession;

import se.solit.timeit.dao.RoleDAO;
import se.solit.timeit.entities.Role;
import se.solit.timeit.entities.User;

import jakarta.ws.rs.core.UriInfo;

public class UserAddView extends BaseView
{
	private final RoleDAO	roleDAO;

	public UserAddView(EntityManagerFactory emf, User user, UriInfo context, HttpSession session)
	{
		super("useradd.ftl", user, context, session);
		roleDAO = new RoleDAO(emf);
	}

	public Collection<Role> getRoles()
	{
		return roleDAO.getRoles();
	}
}
