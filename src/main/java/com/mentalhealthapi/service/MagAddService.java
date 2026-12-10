package com.mentalhealthapi.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.mentalhealthapi.dto.MagaddUserDTO;
import com.mentalhealthapi.exceptions.ResourceNotFoundException;
import com.mentalhealthapi.model.MailmagazineUser;
import com.mentalhealthapi.model.Member;
import com.mentalhealthapi.repository.MailmagazineUserRepository;
import com.mentalhealthapi.repository.MemberRepository;

@Service
public class MagAddService {
	private final MailmagazineUserRepository mailmagazineUserRepository;
	private final MemberRepository memberRepository;

	@Autowired
	public MagAddService(MailmagazineUserRepository mailmagazineUserRepository, MemberRepository memberRepository) {
		this.mailmagazineUserRepository = mailmagazineUserRepository;
		this.memberRepository = memberRepository;
	}

	public MailmagazineUser add(MagaddUserDTO request) {
		// Registrations from the public subscription form are general (一般) subscribers: member = 0.
		// Previously the row was linked to a BBS member by e-mail using member.id, but the list join uses
		// member.memberno, so such subscribers vanished from both the general and the BBS lists (Admin Check 4-4).
		Integer memberId = 0;
		MailmagazineUser mailMagazineUser = new MailmagazineUser();
		mailMagazineUser.setStatus(1);
		// email and email_mob are NOT NULL in the table; a form that sends only one of them must still save.
		mailMagazineUser.setEmailMob(request.getEmailMob() == null ? "" : request.getEmailMob().trim());
		mailMagazineUser.setEmail(request.getEmail() == null ? "" : request.getEmail().trim());
		mailMagazineUser.setName(request.getName());
		mailMagazineUser.setDate(LocalDate.now());
		mailMagazineUser.setMember(memberId);
		return mailmagazineUserRepository.save(mailMagazineUser);

	}

	public String checkEmail(MagaddUserDTO request) {
		if (StringUtils.hasText(request.getEmail())) {
			MailmagazineUser emailResult = mailmagazineUserRepository.findFirstByEmail(request.getEmail());
			if (emailResult != null) {
				return "Email exists in the database.";
			}
		}

		if (StringUtils.hasText(request.getEmailMob())) {
			MailmagazineUser emailMobResult = mailmagazineUserRepository.findFirstByEmailMob(request.getEmailMob());
			if (emailMobResult != null) {
				return "Email mobile exists in the database.";
			}
		}
		return null;
	}

	public Integer getMagId(MagaddUserDTO request) {
		if (StringUtils.hasText(request.getEmail())) {
			MailmagazineUser emailResult = mailmagazineUserRepository.findFirstByEmail(request.getEmail());
			if (emailResult != null) {
				return emailResult.getId();
			}
		}

		if (StringUtils.hasText(request.getEmailMob())) {
			MailmagazineUser emailMobResult = mailmagazineUserRepository.findFirstByEmailMob(request.getEmailMob());
			if (emailMobResult != null) {
				return emailMobResult.getId();
			}
		}
		return 0;
	}

	/**
	 * Public unsubscribe. The caller must prove they know the subscriber's address: the given e-mail
	 * must match the row's PC or mobile e-mail. A wrong id and a wrong e-mail give the same error,
	 * so the endpoint cannot be used to delete or probe other subscribers by id.
	 */
	public String delete(Integer id, String email) {
		if (!StringUtils.hasText(email)) {
			throw new IllegalArgumentException("E-mail is required to unsubscribe");
		}
		String given = email.trim();
		MailmagazineUser existingMailUser = mailmagazineUserRepository.findById(id).orElse(null);
		if (existingMailUser == null
				|| !(given.equalsIgnoreCase(trimOrEmpty(existingMailUser.getEmail()))
						|| given.equalsIgnoreCase(trimOrEmpty(existingMailUser.getEmailMob())))) {
			throw new IllegalArgumentException("Subscriber not found for this e-mail");
		}
		try {
			Integer mem = existingMailUser.getMember();
			mailmagazineUserRepository.delete(existingMailUser);

			if (mem > 0) {
				Optional<Member> memberOptional = memberRepository.findById(mem);
				if (memberOptional.isPresent()) {
					Member member = memberOptional.get();
					member.setMailmagazine(2);
					memberRepository.save(member);
				}
			}

			return "MailmagazineUser deleted successfully";
		} catch (Exception e) {
			return "Failed to delete MailmagazineUser";
		}

	}

	private static String trimOrEmpty(String s) {
		return s == null ? "" : s.trim();
	}

}
