package com.mentalhealthapi.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class TreeListDTO {
	private int id;
	 private String remarkNo;
	 private int ParentId;
	 private String title;
	 private String text;
	 private int remarks;
	 private LocalDateTime date;
	 private int memberid;
	 private String memberName;
	 private String memberIcon;
	 private int count;
	 private String memberId;
	 private List<TreeListDTO> children = new ArrayList<>();
	 
	 public TreeListDTO(int id, String remarkNo, int ParentId, String title, String text, int remarks, LocalDateTime date,int memberid,String memberName,int count,String memberIcon,String memberId) {
		 super();
		this.id = id; 
		this.remarkNo=remarkNo;
		this.ParentId=ParentId;
		this.title=title;
		this.text=text;
		this.setRemarks(remarks);
		this.date=date;
		this.memberid=memberid;
		this.memberName=memberName;
		this.memberIcon=memberIcon;
		this.count=count;
		this.memberId=memberId;
		    
		}
	 
	public int getMemberid() {
		return memberid;
	}

	public void setMemberid(int memberid) {
		this.memberid = memberid;
	}

	public String getMemberName() {
		return memberName;
	}

	public void setMemberName(String memberName) {
		this.memberName = memberName;
	}

	public int getId() {
		return id;
	}
	public void setId(int id) {
		this.id = id;
	}
	public String getRemarkNo() {
		return remarkNo;
	}
	public void setRemarkNo(String remarkNo) {
		this.remarkNo = remarkNo;
	}
	public int getParentId() {
		return ParentId;
	}
	public void setParentId(int parentId) {
		ParentId = parentId;
	}
	public String getTitle() {
		return title;
	}
	public void setTitle(String title) {
		this.title = title;
	}
	public String getText() {
		return text;
	}
	public void setText(String text) {
		this.text = text;
	}
	public int getRemarks() {
		return remarks;
	}
	public void setRemarks(int remarks) {
		this.remarks = remarks;
	}
	public LocalDateTime getDate() {
		return date;
	}
	public void setDate(LocalDateTime date) {
		this.date = date;
	}
	public int getCount() {
		return count;
	}
	public void setCount(int count) {
		this.count = count;
	}
	public String getMemberIcon() {
		return memberIcon;
	}
	public void setMemberIcon(String icon) {
		this.memberIcon = memberIcon;
	}
	public String getMemberId() {
		return memberId;
	}
	public void setMemberId(String memberId) {
		this.memberId = memberId;
	}
	public List<TreeListDTO> getChildren() {
		return children;
	}
	public void setChildren(List<TreeListDTO> children) {
		this.children = children;
	}
}
