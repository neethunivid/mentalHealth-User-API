package com.mentalhealthapi.service;

import org.springframework.data.domain.Sort;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.ArrayList;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Pageable;

import com.mentalhealthapi.dto.MemberRemarkDTO;
import com.mentalhealthapi.dto.RemarkDTO;
import com.mentalhealthapi.dto.RemarkResponseDTO;
import com.mentalhealthapi.dto.RemarkWithMemberDetailsDTO;
import com.mentalhealthapi.dto.TreeDTO;
import com.mentalhealthapi.dto.TreeListDTO;
import com.mentalhealthapi.model.Config;
import com.mentalhealthapi.model.Member;
import com.mentalhealthapi.model.NgWords;
import com.mentalhealthapi.model.Remarks;
import com.mentalhealthapi.repository.ConfigRepository;
import com.mentalhealthapi.repository.MemberRepository;
import com.mentalhealthapi.repository.NgWordsRepository;
import com.mentalhealthapi.repository.RemarksRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class TreeService {
	private final MemberRepository memberRepository;
	private final ConfigRepository configRepository;
	private final RemarksRepository remarkRepository;
	private final NgWordsRepository ngWordRepository;

	@Autowired
	public TreeService(MemberRepository memberRepository, ConfigRepository configRepository,
			RemarksRepository remarkRepository, NgWordsRepository ngWordRepository) {
		this.memberRepository = memberRepository;
		this.configRepository = configRepository;
		this.remarkRepository = remarkRepository;
		this.ngWordRepository = ngWordRepository;
	}

	public Remarks saveReply(RemarkDTO request) {
		List<Integer> ar = null;
		String title = generateTitle(request.getRemarkId(), ar);
		Remarks rmks = remarkRepository.findById(request.getRemarkId()).orElse(null);
		int type = findNodType(request.getRemarkId());
		int cnt = replyCount(request.getRemarkId()) + 1;

		String rmk_title = "re:" + cnt + " " + rmks.getTitle();
		String rmkTitle = (request.getTitle() != null && !request.getTitle().isEmpty()) ? request.getTitle()
				: request.getRemarkTitle();

		// --- Block NG members: not allowed to reply at all ---
		if (isBlockedMember(request.getMemberId())) {
			throw new IllegalArgumentException("発言はできないようになっています。");
		}

		// --- NG Word check: block before saving for all remaining members ---
		if (!isNGWordsChecking(request.getText())) {
			System.out.println(request.getText());
			throw new IllegalArgumentException("Reply contains prohibited NG words and cannot be submitted.");
		}
		if (rmkTitle != null && !isNGWordsChecking(rmkTitle)) {
			throw new IllegalArgumentException("Reply title contains prohibited NG words and cannot be submitted.");
		}

		String cleanedText;
		String cleanedRmkTitle;
		int approvedStatus = 0; // default: pending approval

		if (remarksAutoApproval()) {
			// Auto-approval ON: XSS clean and auto-approve
			cleanedText = xssClean(request.getText());
			cleanedRmkTitle = xssClean(rmkTitle != null ? rmkTitle : "");
			approvedStatus = 1;
		} else {
			// Auto-approval OFF: save as pending
			cleanedText = request.getText();
			cleanedRmkTitle = rmkTitle != null ? rmkTitle : "";
		}

		// Initialize and save the new remark
		Remarks newRemark = new Remarks();
		newRemark.setMember(request.getMemberId());
		newRemark.setTitle(cleanedRmkTitle);
		newRemark.setText(cleanedText);
		newRemark.setDate(LocalDateTime.now());
		newRemark.setOrgCreatedDate(LocalDateTime.now());
		newRemark.setRemarks(request.getParentRemark());
		newRemark.setStatus(approvedStatus);
		newRemark.setRemarkNo("RMK");

		// Set the appropriate type flags based on 'type'
		switch (request.getType()) {
			case 1:
				newRemark.setNormal((byte) 1);
				break;
			case 2:
				newRemark.setAnxiety((byte) 1);
				break;
			case 3:
				newRemark.setBlackmail((byte) 1);
				break;
			case 4:
				newRemark.setOther((byte) 1);
				break;
			case 5:
				newRemark.setGrowingup((byte) 1);
				break;
			case 6:
				newRemark.setDiary((byte) 1);
				break;
		}

		remarkRepository.save(newRemark);

		// Generate and set remark number
		String remarkNo = generateRMKNo(newRemark.getId());
		newRemark.setRemarkNo(remarkNo);
		remarkRepository.save(newRemark);
		return newRemark;
	}

	public int replyCount(int remarkId) {

		int status = 1;
		// Use the repository method to count replies for the given remark ID
		int count = remarkRepository.countByRemarksAndStatus(remarkId, status);
		// Convert the long count to int and return it
		return count;
	}

	public int findNodType(int nodId) {
		Remarks remark = remarkRepository.findById(nodId).orElse(null);

		if (remark != null) {
			if (remark.getNormal() == 1) {
				return 1;
			} else if (remark.getAnxiety() == 1) {
				return 2;
			} else if (remark.getBlackmail() == 1) {
				return 3;
			} else if (remark.getOther() == 1) {
				return 4;
			} else if (remark.getGrowingup() == 1) {
				return 5;
			}
		}

		// Return a default value or handle the case when no type is found
		return 0;
	}
	//
	// private String generateTitle(int remarkId) {
	// // TODO Auto-generated method stub
	// return null;
	// }

	private String generateTitle(int id, List<Integer> ar) {
		if (ar == null) {
			ar = new ArrayList<>();
		}
		Optional<Remarks> optionalRemarks = remarkRepository.findById(id);
		if (optionalRemarks.isPresent()) {
			Remarks remarks = optionalRemarks.get();
			ar.add(getPosition(remarks.getId(), remarks.getRemarks()));

			if (remarks.getRemarks() != null && remarks.getRemarks() > 0) {
				return generateTitle(remarks.getRemarks(), ar);
			} else {
				Collections.reverse(ar);
				int cnt = ar.size();
				ar.set(cnt - 1, ar.get(cnt - 1) + 1);
				String title = ar.stream().map(Object::toString).collect(Collectors.joining("-"));
				return "Re" + title + " " + remarks.getTitle();
			}
		} else {
			return "";
		}
	}

	public int getPosition(int id, int parentId) {

		List<Integer> remarkIds = remarkRepository.findIdsByRemarksOrderByid(parentId);
		int position = 1;

		for (Integer remarkId : remarkIds) {
			if (remarkId.equals(id)) {
				break;
			}
			position++;
		}

		return position;
	}

	public String xssClean(String input) {
		// Remove invisible characters
		input = input.trim();

		// URL decode
		input = URLDecoder.decode(input, StandardCharsets.UTF_8);

		// Use Jsoup to sanitize HTML
		Safelist safelist = Safelist.relaxed();
		Document document = Jsoup.parseBodyFragment(input);
		document.outputSettings().prettyPrint(false); // Prevent pretty-printing
		String cleanHtml = Jsoup.clean(document.body().html(), safelist);

		return cleanHtml;
	}

	private boolean isNGWordsChecking(String input) {
		if (input == null) {
			return true;
		}
		String normalizedInput = input.trim().toLowerCase(Locale.ROOT);
		if (normalizedInput.isEmpty()) {
			return true;
		}

		List<NgWords> ngWordsList = ngWordRepository.findAll();
		for (NgWords ngWord : ngWordsList) {
			String word = ngWord.getText();
			if (word != null) {
				String normalizedWord = word.trim().toLowerCase(Locale.ROOT);
				if (!normalizedWord.isEmpty() && normalizedInput.contains(normalizedWord)) {
					return false; // NG word found, not approved
				}
			}
		}

		return true; // No NG words found, approved
	}

	private String generateRMKNo(long remarkId) {
		return "RMK_" + remarkId;

	}

	public boolean isBlockedMember(int memberId) {
		// Assuming your Member entity has a property named "ngMember"
		Member member = memberRepository.findById(memberId).orElse(null);
		System.out.println("MEMBER " + member.getNgMember());
		if (member != null && member.getNgMember() == 1) {
			return true;
		} else {
			return false;
		}
	}

	public boolean remarksAutoApproval() {
		Optional<Config> configOptional = configRepository.findByKey("AUTO_APPROVAL");
		if (configOptional.isPresent()) {
			Config config = configOptional.get();
			return "1".equals(config.getValue()) || Boolean.parseBoolean(config.getValue());
		} else {
			return false;
		}
	}

	public List<TreeDTO> treeView(MemberRemarkDTO request) {
		String type = request.getType();
		List<Object[]> result = remarkRepository.findRemarkHierarchyTreeByType(type);

		List<TreeDTO> treeDTOList = result.stream()
				.map(row -> new TreeDTO(
						(int) row[0], // id
						(String) row[1], // remarkNo
						(int) row[2], // ParentId
						(String) row[3], // title
						(String) row[4], // text
						(int) row[5], // remarks
						row[6] != null ? ((Timestamp) row[6]).toLocalDateTime().toLocalDate() : null // date
				))
				.collect(Collectors.toList());

		return treeDTOList;
	}

	public List<TreeListDTO> treeList(MemberRemarkDTO request, int page, int size) {
		Logger logger = LoggerFactory.getLogger(this.getClass());
		String type = request.getType();
		String title = request.getTitle();
		Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id"));
		Page<Object[]> resultPage = remarkRepository.findRemarkHierarchyTreeListByType(type, title, pageable);

		if (resultPage.hasContent()) {
			return resultPage.getContent().stream()
					.map(row -> {
						int parentId = (int) row[0];
						String memberIcon = row[10] != null ? row[10].toString() : null; // null-safe
						String memberId = row[11] != null ? row[11].toString() : null; // unique memberid
						int childCount = remarkRepository.findChildCount(parentId);

						return new TreeListDTO(
								(int) row[0], // id
								(String) row[1], // remarkNo
								(int) row[2], // parentId
								(String) row[3], // title
								(String) row[4], // text
								(int) row[5], // remarks
								row[6] != null ? ((Timestamp) row[6]).toLocalDateTime() : null, // date
								(int) row[7], // memberId
								(String) row[8], // memberName
								childCount, // count
								memberIcon, // member icon (nullable)
								memberId);
					})
					.collect(Collectors.toList());
		} else {
			logger.debug("No results found for type: {}", type);
			return Collections.emptyList();
		}
	}

	/**
	 * Lists the 15 most recent matching parent remarks with their descendants.
	 */
	public List<TreeListDTO> recentList(MemberRemarkDTO request) {
		List<Object[]> rows = remarkRepository.findRecentRemarksByType(request.getType());
		if (rows == null || rows.isEmpty()) {
			return Collections.emptyList();
		}
		Map<Integer, TreeListDTO> dtoMap = new java.util.LinkedHashMap<>();
		for (Object[] row : rows) {
			TreeListDTO dto = mapRowToTreeListDTO(row, 0);
			dtoMap.put(dto.getId(), dto);
		}
		List<TreeListDTO> roots = new ArrayList<>();
		for (TreeListDTO dto : dtoMap.values()) {
			int parentId = dto.getParentId();
			if (parentId != 0 && dtoMap.containsKey(parentId)) {
				dtoMap.get(parentId).getChildren().add(dto);
			} else {
				roots.add(dto);
			}
		}
		return roots;
	}

	private TreeListDTO mapRowToTreeListDTO(Object[] row, int childCount) {
		String memberIcon = row[10] != null ? row[10].toString() : null;
		String memberId = row[11] != null ? row[11].toString() : null;
		return new TreeListDTO(
				(int) row[0], // id
				(String) row[1], // remarkNo
				(int) row[2], // parentId
				(String) row[3], // title
				(String) row[4], // text
				(int) row[5], // remarks
				row[6] != null ? ((Timestamp) row[6]).toLocalDateTime() : null, // date
				(int) row[7], // memberno
				(String) row[8], // memberName
				childCount, // count
				memberIcon, // member icon (nullable)
				memberId // unique memberid
		);
	}

	public Remarks addRemarks(RemarkDTO request) {
		// --- Block NG members: not allowed to post remarks ---
		if (isBlockedMember(request.getMemberId())) {
			throw new IllegalArgumentException("発言はできないようになっています。");
		}

		// --- NG Word check: block before saving ---
		if (request.getText() != null && !isNGWordsChecking(request.getText())) {
			throw new IllegalArgumentException("このコメントには禁止ワード（不適切な表現）が含まれているため、送信できません。");
		}
		if (request.getTitle() != null && !isNGWordsChecking(request.getTitle())) {
			throw new IllegalArgumentException("このコメントタイトルには禁止ワード（不適切な表現）が含まれているため、送信できません。");
		}

		Remarks remarks = new Remarks();
		Integer type = request.getType();
		switch (type) {
			case 1:
				remarks.setNormal((byte) 1);
				break;
			case 2:
				remarks.setAnxiety((byte) 1);
				break;
			case 3:
				remarks.setBlackmail((byte) 1);
				break;
			case 4:
				remarks.setOther((byte) 1);
				break;
			case 5:
				remarks.setGrowingup((byte) 1);
				break;
			case 6:
				remarks.setDiary((byte) 1);
				break;
			default:
				// Handle invalid type
				break;
		}
		remarks.setTitle(request.getTitle());
		remarks.setText(request.getText());
		remarks.setMember(request.getMemberId());
		remarks.setStatus(0);
		remarks.setDate(LocalDateTime.now());
		remarks.setRemarkNo("RMK");
		remarks.setRemarks(0);
		remarkRepository.save(remarks);
		remarks.setRemarkNo(generateRMKNo(remarks.getId()));
		return remarkRepository.save(remarks);

	}

	public Long getCountOfFilteredMembers(MemberRemarkDTO request) {
		Long result = remarkRepository.countRemarkHierarchyTreeByType(request.getType());
		return result;
	}

	public List<RemarkResponseDTO> getAllChildRemarks(Integer parentId) {
		List<RemarkResponseDTO> childRemarks = new ArrayList<>();
		fetchChildRemarks(parentId, childRemarks);
		return childRemarks;
	}

	private void fetchChildRemarks(Integer parentId, List<RemarkResponseDTO> childRemarks) {
		List<Object[]> directChildRemarks = remarkRepository.findByRemarksAndStatus(parentId, 1);
		for (Object[] row : directChildRemarks) {
			RemarkResponseDTO remark = new RemarkResponseDTO(
					(Integer) row[0], // id
					(String) row[1], // remarkNo
					(String) row[2], // title
					(String) row[3], // text
					(LocalDateTime) row[4], // date
					(Integer) row[5], // status
					(Integer) row[6], // member
					(Integer) row[7], // remarks
					(String) row[8], // memberName
					(Integer) row[9], // memberSex
					(String) row[10],
					(String) row[11]);
			childRemarks.add(remark);
			fetchChildRemarks(remark.getId(), childRemarks);
		}
	}

}
