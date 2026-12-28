package com.canteen.service.impl;

import com.canteen.constant.MessageConstant;
import com.canteen.context.BaseContext;
import com.canteen.entity.AddressBook;
import com.canteen.exception.AddressBookBusinessException;
import com.canteen.mapper.AddressBookMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AddressBookServiceImplTest {

    @Mock
    private AddressBookMapper addressBookMapper;

    @InjectMocks
    private AddressBookServiceImpl addressBookService;

    @BeforeEach
    void setUp() {
        BaseContext.setCurrentId(5L);
    }

    @AfterEach
    void tearDown() {
        BaseContext.removeCurrentId();
    }

    private AddressBook addressBook(Long id, Long userId) {
        AddressBook addressBook = new AddressBook();
        addressBook.setId(id);
        addressBook.setUserId(userId);
        addressBook.setConsignee("测试用户");
        return addressBook;
    }

    @Test
    void getById_shouldReturnOwnAddress() {
        AddressBook addressBook = addressBook(1L, 5L);
        when(addressBookMapper.getById(1L)).thenReturn(addressBook);

        AddressBook result = addressBookService.getById(1L);

        assertSame(addressBook, result);
    }

    @Test
    void getById_shouldRejectOtherUserAddress() {
        when(addressBookMapper.getById(1L)).thenReturn(addressBook(1L, 9L));

        AddressBookBusinessException ex = assertThrows(AddressBookBusinessException.class,
                () -> addressBookService.getById(1L));

        assertEquals(MessageConstant.ADDRESS_ACCESS_DENIED, ex.getMessage());
    }

    @Test
    void getById_shouldRejectWhenAddressNotFound() {
        when(addressBookMapper.getById(1L)).thenReturn(null);

        AddressBookBusinessException ex = assertThrows(AddressBookBusinessException.class,
                () -> addressBookService.getById(1L));

        assertEquals(MessageConstant.ADDRESS_NOT_FOUND, ex.getMessage());
    }

    @Test
    void update_shouldUpdateOwnAddress() {
        AddressBook addressBook = addressBook(1L, 5L);
        addressBook.setDetail("新地址");
        when(addressBookMapper.getById(1L)).thenReturn(addressBook(1L, 5L));

        addressBookService.update(addressBook);

        verify(addressBookMapper).update(addressBook);
    }

    @Test
    void update_shouldRejectOtherUserAddress() {
        AddressBook addressBook = addressBook(1L, 5L);
        when(addressBookMapper.getById(1L)).thenReturn(addressBook(1L, 9L));

        AddressBookBusinessException ex = assertThrows(AddressBookBusinessException.class,
                () -> addressBookService.update(addressBook));

        assertEquals(MessageConstant.ADDRESS_ACCESS_DENIED, ex.getMessage());
        verify(addressBookMapper, never()).update(any());
    }

    @Test
    void deleteById_shouldDeleteOwnAddress() {
        when(addressBookMapper.getById(1L)).thenReturn(addressBook(1L, 5L));

        addressBookService.deleteById(1L);

        verify(addressBookMapper).deleteById(1L);
    }

    @Test
    void deleteById_shouldRejectOtherUserAddress() {
        when(addressBookMapper.getById(1L)).thenReturn(addressBook(1L, 9L));

        AddressBookBusinessException ex = assertThrows(AddressBookBusinessException.class,
                () -> addressBookService.deleteById(1L));

        assertEquals(MessageConstant.ADDRESS_ACCESS_DENIED, ex.getMessage());
        verify(addressBookMapper, never()).deleteById(any());
    }

    @Test
    void deleteById_shouldRejectWhenAddressNotFound() {
        when(addressBookMapper.getById(1L)).thenReturn(null);

        AddressBookBusinessException ex = assertThrows(AddressBookBusinessException.class,
                () -> addressBookService.deleteById(1L));

        assertEquals(MessageConstant.ADDRESS_NOT_FOUND, ex.getMessage());
        verify(addressBookMapper, never()).deleteById(any());
    }
}
